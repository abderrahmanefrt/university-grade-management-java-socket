package fr.campus.cli;

import fr.campus.contrat.ServiceNotes;
import fr.campus.contrat.ServiceNotes.*;
import fr.campus.reseau.ClientSocket;
import java.io.BufferedReader;
import java.io.Console;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Client interactif en ligne de commande du service Socket central. */
public final class ClientCli {
    private static final Console CONSOLE = System.console();
    private static final BufferedReader LECTEUR = new BufferedReader(new InputStreamReader(System.in));

    private ClientCli() {}

    public static void main(String[] args) {
        if (args.length != 1 || (!args[0].equals("etudiant") && !args[0].equals("professeur"))) {
            System.err.println("Usage : ClientCli etudiant|professeur");
            System.exit(2);
        }
        try {
            executer(args[0]);
        } catch (IOException e) {
            System.err.println("Client Socket indisponible : " + e.getMessage());
            System.exit(1);
        } catch (Refus e) {
            System.err.println("Accès refusé : " + e.getMessage());
            System.exit(1);
        }
    }

    private static void executer(String mode) throws IOException, Refus {
        int port = Integer.parseInt(System.getenv().getOrDefault("CAMPUS_SOCKET_PORT", "9090"));
        ServiceNotes service = ClientSocket.connecter("127.0.0.1", port);
        System.out.println("Connexion au service Socket 127.0.0.1:" + port);
        String identifiant = lire("Identifiant : ");
        String motDePasse = lireMotDePasse();
        String session = service.connecter(identifiant, motDePasse);
        try {
            Profil profil = service.profil(session);
            boolean etudiant = mode.equals("etudiant");
            if (etudiant == profil.peutGererNotes() || (!etudiant && !profil.professeur())) {
                throw new Refus(Motif.INTERDIT, "Ce compte ne correspond pas au rôle demandé.");
            }
            System.out.println("Connecté : " + profil.nom() + " (" + profil.identifiant() + ")");
            if (etudiant) menuEtudiant(service, session, profil);
            else menuProfesseur(service, session);
        } finally {
            service.deconnecter(session);
            System.out.println("Déconnecté.");
        }
    }

    private static void menuEtudiant(ServiceNotes service, String session, Profil profil)
            throws IOException {
        while (true) {
            System.out.println("\n1. Consulter mes notes\n2. Consulter ma moyenne\n0. Déconnexion");
            String choix = lire("Choix : ");
            if (choix == null || choix.equals("0")) return;
            if (choix.equals("1")) {
                try {
                    afficherReleve(service.consulter(session, profil.identifiant()));
                } catch (Refus e) {
                    System.out.println("Consultation refusée : " + e.getMessage());
                }
            } else if (choix.equals("2")) {
                try {
                    Releve releve = service.consulter(session, profil.identifiant());
                    System.out.println("Moyenne pondérée : " + nombre(releve.moyenne()) + "/20");
                } catch (Refus e) {
                    System.out.println("Consultation refusée : " + e.getMessage());
                }
            } else {
                System.out.println("Choix invalide.");
            }
        }
    }

    private static void menuProfesseur(ServiceNotes service, String session) throws IOException {
        while (true) {
            System.out.println("\n1. Consulter les étudiants\n2. Ajouter ou modifier une note\n0. Déconnexion");
            String choix = lire("Choix : ");
            if (choix == null || choix.equals("0")) return;
            try {
                if (choix.equals("1")) afficherEtudiants(service.etudiants(session));
                else if (choix.equals("2")) modifierNote(service, session);
                else System.out.println("Choix invalide.");
            } catch (Refus e) {
                System.out.println("Opération refusée : " + e.getMessage());
            } catch (IOException e) {
                System.out.println("Écriture impossible : " + e.getMessage());
            }
        }
    }

    private static void afficherEtudiants(List<Profil> etudiants) {
        System.out.println("Étudiants :");
        for (Profil etudiant : etudiants) {
            System.out.println("  " + etudiant.identifiant() + " - " + etudiant.nom());
        }
    }

    private static void modifierNote(ServiceNotes service, String session) throws IOException, Refus {
        List<Profil> etudiants = service.etudiants(session);
        afficherEtudiants(etudiants);
        String choixEtudiant = lire("Matricule de l’étudiant : ");
        if (choixEtudiant == null) return;
        String id = choixEtudiant.strip().toUpperCase(Locale.ROOT);
        if (etudiants.stream().noneMatch(p -> p.identifiant().equals(id))) {
            System.out.println("Étudiant introuvable.");
            return;
        }
        Releve releve = service.consulter(session, id);
        System.out.println("Modules :");
        for (Ligne ligne : releve.lignes()) {
            System.out.println("  " + ligne.matiere().code() + " - " + ligne.matiere().libelle()
                    + " | note : " + nombre(ligne.note()) + " | version : " + ligne.version());
        }
        String choixModule = lire("Module : ");
        if (choixModule == null) return;
        String code = choixModule.strip().toUpperCase(Locale.ROOT);
        Ligne ligne = releve.lignes().stream()
                .filter(l -> l.matiere().code().equals(code)).findFirst().orElse(null);
        if (ligne == null) {
            System.out.println("Module introuvable.");
            return;
        }
        String note = lire("Note sur 20 : ");
        if (note == null) return;
        service.enregistrer(session, id, code, note, ligne.version());
        System.out.println("Note enregistrée pour " + id + " (" + code + ").");
    }

    private static void afficherReleve(Releve releve) {
        System.out.println("Relevé de " + releve.etudiant().nom() + " (" + releve.etudiant().identifiant() + ") :");
        for (Ligne ligne : releve.lignes()) {
            System.out.println("  " + ligne.matiere().code() + " : " + nombre(ligne.note())
                    + "/20 - " + ligne.matiere().libelle());
        }
        System.out.println("Moyenne pondérée : " + nombre(releve.moyenne()) + "/20");
    }

    private static String nombre(BigDecimal valeur) {
        return valeur == null ? "En attente" : valeur.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private static String lire(String invite) throws IOException {
        if (CONSOLE != null) return CONSOLE.readLine("%s", invite);
        System.out.print(invite);
        System.out.flush();
        return LECTEUR.readLine();
    }

    private static String lireMotDePasse() throws IOException {
        if (CONSOLE != null) {
            char[] caracteres = CONSOLE.readPassword("Mot de passe : ");
            if (caracteres == null) return null;
            try {
                return new String(caracteres);
            } finally {
                Arrays.fill(caracteres, '\0');
            }
        }
        return lire("Mot de passe : ");
    }
}
