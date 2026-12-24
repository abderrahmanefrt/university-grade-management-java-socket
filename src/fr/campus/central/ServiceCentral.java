package fr.campus.central;

import fr.campus.contrat.ServiceNotes;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

final class ServiceCentral implements ServiceNotes {
    private record Session(Profil profil, Instant expiration) {}
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final SecureRandom aleatoire = new SecureRandom();
    private final DepotNotes depot;

    ServiceCentral(DepotNotes depot) { this.depot = depot; }

    @Override public String connecter(String id, String motDePasse) throws ReseauException, Refus {
        Profil profil;
        try {
            profil = Promotion.authentifier(id, motDePasse);
        } catch (GeneralSecurityException e) {
            throw new ReseauException("Authentification indisponible.", e);
        }
        if (profil == null) throw new Refus(Motif.IDENTIFIANTS, "Identifiant ou mot de passe incorrect.");
        Instant maintenant = Instant.now();
        sessions.values().removeIf(s -> !s.expiration.isAfter(maintenant));
        byte[] octets = new byte[32];
        aleatoire.nextBytes(octets);
        String jeton = Base64.getUrlEncoder().withoutPadding().encodeToString(octets);
        sessions.put(jeton, new Session(profil, maintenant.plusSeconds(1800)));
        return jeton;
    }

    @Override public void deconnecter(String session) {
        if (session != null) sessions.remove(session);
    }

    @Override public Profil profil(String session) throws Refus {
        Session s = session == null ? null : sessions.get(session);
        if (s != null && s.expiration.isAfter(Instant.now())) return s.profil;
        if (s != null) sessions.remove(session, s);
        throw new Refus(Motif.SESSION, "Connectez-vous pour accéder à votre espace.");
    }

    private Profil exigerGestionNotes(String session) throws Refus {
        Profil profil = profil(session);
        if (!profil.peutGererNotes())
            throw new Refus(Motif.INTERDIT, "Accès réservé au service de scolarité ou à un professeur.");
        return profil;
    }

    @Override public List<Profil> etudiants(String session) throws Refus {
        exigerGestionNotes(session);
        return Promotion.ETUDIANTS;
    }

    @Override public Releve consulter(String session, String matricule) throws Refus {
        Profil demandeur = profil(session);
        String identifiantDemande = matricule == null ? "" : matricule.strip().toUpperCase(Locale.ROOT);
        if (!demandeur.peutGererNotes() && !demandeur.identifiant().equals(identifiantDemande))
            throw new Refus(Motif.INTERDIT, "Vous pouvez uniquement consulter votre propre relevé.");
        Releve releve = depot.consulter(matricule);
        if (demandeur.professeur()) {
            String module = demandeur.matiereAutorisee();
            if (module == null) throw new Refus(Motif.INTERDIT, "Aucune matière n’est attribuée à ce compte.");
            List<Ligne> lignes = releve.lignes().stream()
                    .filter(l -> l.matiere().code().equals(module)).toList();
            if (lignes.isEmpty()) throw new Refus(Motif.INTERDIT, "Matière non attribuée.");
            return new Releve(releve.etudiant(), lignes, null, lignes.get(0).note() == null ? 0 : 1);
        }
        return releve;
    }

    @Override public void enregistrer(String session, String matricule, String module, String note, long version)
            throws Refus, ReseauException {
        Profil profil = exigerGestionNotes(session);
        if (profil.professeur() && !Objects.equals(profil.matiereAutorisee(), module))
            throw new Refus(Motif.INTERDIT, "Vous ne pouvez gérer que les notes de votre matière.");
        try {
            depot.enregistrer(matricule, module, note, version);
        } catch (IOException e) {
            throw new ReseauException("Écriture du fichier impossible.", e);
        }
    }
}
