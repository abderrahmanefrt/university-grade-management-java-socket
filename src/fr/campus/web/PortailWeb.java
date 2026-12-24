package fr.campus.web;

import com.sun.net.httpserver.*;
import fr.campus.contrat.ServiceNotes;
import fr.campus.contrat.ServiceNotes.*;
import fr.campus.reseau.ClientSocket;
import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.Executors;

public final class PortailWeb {
    private final ServiceNotes service;
    private final byte[] style;
    private final byte[] script;

    public PortailWeb(int portSocket) throws IOException {
        service = new ClientSocket("127.0.0.1", portSocket);
        style = Files.readAllBytes(Path.of("web", "style.css"));
        script = Files.readAllBytes(Path.of("web", "app.js"));
    }

    public void demarrer(String adresse, int port) throws IOException {
        HttpServer http = HttpServer.create(new InetSocketAddress(adresse, port), 32);
        http.createContext("/", this::traiter);
        http.setExecutor(Executors.newFixedThreadPool(8));
        http.start();
        System.out.println("Portail web : http://" + adresse + ":" + http.getAddress().getPort() + "/");
    }

    private void traiter(HttpExchange http) throws IOException {
        http.getResponseHeaders().set("Cache-Control", "no-store");
        http.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        http.getResponseHeaders().set("Referrer-Policy", "same-origin");
        http.getResponseHeaders().set("Content-Security-Policy",
                "default-src 'none'; style-src 'self'; script-src 'self'; form-action 'self'; base-uri 'none'; frame-ancestors 'none'");
        try {
            router(http);
        } catch (Refus e) {
            if (e.motif == Motif.SESSION) {
                cookie(http, "", 0);
                html(http, 401, Pages.connexion(e.getMessage(), ""));
            } else {
                html(http, statut(e), Pages.erreur(e.getMessage()));
            }
        } catch (ReseauException e) {
            System.err.println("Appel Socket interrompu : " + e);
            html(http, 503, Pages.erreur("Le service central est indisponible. Consultez le relevé avant de réessayer."));
        } catch (IllegalArgumentException e) {
            html(http, 400, Pages.erreur("Les données de la demande sont incorrectes."));
        } finally {
            http.close();
        }
    }

    private void router(HttpExchange http) throws IOException, Refus {
        String chemin = http.getRequestURI().getPath();
        String methode = http.getRequestMethod();
        Set<String> lectures = Set.of("/", "/style.css", "/app.js", "/releve", "/saisie");
        Set<String> ecritures = Set.of("/connexion", "/deconnexion", "/notes");
        if (!lectures.contains(chemin) && !ecritures.contains(chemin)) {
            html(http, 404, Pages.erreur("Cette page est introuvable."));
            return;
        }
        boolean post = ecritures.contains(chemin);
        String attendue = post ? "POST" : "GET";
        if (!attendue.equals(methode)) {
            http.getResponseHeaders().set("Allow", attendue);
            html(http, 405, Pages.erreur("Méthode HTTP incorrecte."));
            return;
        }
        if (chemin.equals("/style.css")) {
            envoyer(http, 200, "text/css", style);
            return;
        }
        if (chemin.equals("/app.js")) {
            envoyer(http, 200, "text/javascript", script);
            return;
        }
        String session = jeton(http);
        if (chemin.equals("/") && session == null) {
            html(http, 200, Pages.connexion("", ""));
            return;
        }
        Map<String, String> donnees;
        if (post) {
            // Un navigateur moderne indique l'origine d'une soumission de formulaire.
            String origine = http.getRequestHeaders().getFirst("Origin");
            String hote = http.getRequestHeaders().getFirst("Host");
            boolean origineValide = hote != null
                    && (("http://" + hote).equalsIgnoreCase(origine)
                        || ("https://" + hote).equalsIgnoreCase(origine));
            if (!origineValide) {
                html(http, 403, Pages.erreur("Le formulaire doit être envoyé depuis ce portail."));
                return;
            }
            String type = http.getRequestHeaders().getFirst("Content-Type");
            if (type == null || !type.split(";", 2)[0].strip().equalsIgnoreCase("application/x-www-form-urlencoded")) {
                html(http, 415, Pages.erreur("Format de formulaire inconnu."));
                return;
            }
            byte[] corps = http.getRequestBody().readNBytes(8193);
            if (corps.length > 8192) {
                html(http, 413, Pages.erreur("Le formulaire est trop volumineux."));
                return;
            }
            donnees = parametres(new String(corps, StandardCharsets.UTF_8));
        } else {
            donnees = parametres(http.getRequestURI().getRawQuery());
        }
        if (chemin.equals("/connexion")) {
            String id = donnees.get("identifiant");
            try {
                String nouveau = service.connecter(id, donnees.get("motDePasse"));
                service.deconnecter(session);
                cookie(http, nouveau, 1800);
                rediriger(http, "/releve");
            } catch (Refus e) {
                html(http, statut(e), Pages.connexion(e.getMessage(), id));
            }
            return;
        }
        if (chemin.equals("/deconnexion")) {
            service.deconnecter(session);
            cookie(http, "", 0);
            rediriger(http, "/");
            return;
        }
        Profil profil = service.profil(session);
        String id = donnees.get("etudiant");
        if (chemin.equals("/") || chemin.equals("/releve")) {
            boolean gestion = profil.peutGererNotes();
            List<Profil> choix = gestion ? service.etudiants(session) : List.of();
            if (id == null) id = gestion ? choix.get(0).identifiant() : profil.identifiant();
            Releve releve = service.consulter(session, id);
            html(http, 200, Pages.tableau(profil, releve, choix,
                    gestion && "1".equals(donnees.get("enregistre"))));
            return;
        }
        if (!profil.peutGererNotes())
            throw new Refus(Motif.INTERDIT, "Accès réservé au service de scolarité ou à un professeur.");
        String module = donnees.get("module");
        if (profil.professeur() && !Objects.equals(profil.matiereAutorisee(), module))
            throw new Refus(Motif.INTERDIT, "Vous ne pouvez gérer que les notes de votre matière.");
        if (chemin.equals("/notes")) {
            long version = Long.parseLong(donnees.get("version"));
            String note = donnees.get("note");
            try {
                service.enregistrer(session, id, module, note, version);
                rediriger(http, "/releve?etudiant=" + id + "&enregistre=1");
            } catch (Refus e) {
                if (e.motif != Motif.CONFLIT && e.motif != Motif.NOTE_INVALIDE) throw e;
                Releve r = service.consulter(session, id);
                Ligne l = ligne(r, module);
                boolean conflit = l.version() != version;
                String erreur = conflit ? "Le relevé a changé. Vérifiez la note actuelle avant de reprendre la saisie." : e.getMessage();
                html(http, conflit ? 409 : statut(e), Pages.saisie(profil, r, l, conflit ? valeur(l) : note, erreur));
            }
        } else {
            Releve r = service.consulter(session, id);
            Ligne l = ligne(r, module);
            html(http, 200, Pages.saisie(profil, r, l, valeur(l), ""));
        }
    }

    private static Ligne ligne(Releve r, String module) throws Refus {
        return r.lignes().stream().filter(l -> l.matiere().code().equals(module)).findFirst()
                .orElseThrow(() -> new Refus(Motif.INTROUVABLE, "Module introuvable."));
    }

    private static String valeur(Ligne l) {
        return l.note() == null ? "" : l.note().toPlainString().replace('.', ',');
    }

    private static int statut(Refus e) {
        return switch (e.motif) {
            case IDENTIFIANTS, SESSION -> 401;
            case INTERDIT -> 403;
            case INTROUVABLE -> 404;
            case NOTE_INVALIDE -> 422;
            case CONFLIT -> 409;
        };
    }

    private static Map<String, String> parametres(String texte) {
        Map<String, String> resultat = new HashMap<>();
        if (texte == null || texte.isEmpty()) return resultat;
        for (String paire : texte.split("&")) {
            String[] morceaux = paire.split("=", 2);
            if (morceaux.length != 2) throw new IllegalArgumentException();
            String cle = URLDecoder.decode(morceaux[0], StandardCharsets.UTF_8);
            String valeur = URLDecoder.decode(morceaux[1], StandardCharsets.UTF_8);
            if (resultat.put(cle, valeur) != null) throw new IllegalArgumentException();
        }
        return resultat;
    }

    private static String jeton(HttpExchange http) {
        for (String entete : http.getRequestHeaders().getOrDefault("Cookie", List.of())) {
            for (String element : entete.split(";")) {
                String cookie = element.strip();
                if (cookie.startsWith("campus_session=")) return cookie.substring("campus_session=".length());
            }
        }
        return null;
    }

    private static void cookie(HttpExchange http, String valeur, int secondes) {
        http.getResponseHeaders().set("Set-Cookie", "campus_session=" + valeur +
                "; Path=/; HttpOnly; SameSite=Strict; Max-Age=" + secondes);
    }

    private static void rediriger(HttpExchange http, String chemin) throws IOException {
        http.getResponseHeaders().set("Location", chemin);
        http.sendResponseHeaders(303, -1);
    }

    private static void html(HttpExchange http, int statut, String page) throws IOException {
        envoyer(http, statut, "text/html", page.getBytes(StandardCharsets.UTF_8));
    }

    private static void envoyer(HttpExchange http, int statut, String type, byte[] contenu) throws IOException {
        http.getResponseHeaders().set("Content-Type", type + "; charset=UTF-8");
        http.sendResponseHeaders(statut, contenu.length);
        http.getResponseBody().write(contenu);
    }
}
