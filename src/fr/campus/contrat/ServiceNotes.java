package fr.campus.contrat;

import java.io.IOException;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/** Contrat partagé par le serveur central, le portail Web et les clients CLI. */
public interface ServiceNotes {
    String NOM = "Scolarite";

    record Profil(String identifiant, String nom, boolean administrateur, boolean professeur,
                  String matiereAutorisee)
            implements Serializable {
        public Profil(String identifiant, String nom, boolean administrateur) {
            this(identifiant, nom, administrateur, false, null);
        }

        public Profil(String identifiant, String nom, boolean administrateur, boolean professeur) {
            this(identifiant, nom, administrateur, professeur, null);
        }

        public boolean peutGererNotes() {
            return administrateur || professeur;
        }
    }
    record Matiere(String code, String libelle, int coefficient) implements Serializable {}
    record Ligne(Matiere matiere, BigDecimal note, long version) implements Serializable {}
    record Releve(Profil etudiant, List<Ligne> lignes, BigDecimal moyenne, int publiees)
            implements Serializable {}

    enum Motif { IDENTIFIANTS, SESSION, INTERDIT, INTROUVABLE, NOTE_INVALIDE, CONFLIT }

    class Refus extends Exception {
        private static final long serialVersionUID = 1L;
        public final Motif motif;
        public Refus(Motif motif, String message) {
            super(message);
            this.motif = motif;
        }
    }

    class ReseauException extends IOException {
        private static final long serialVersionUID = 1L;
        public ReseauException(String message) {
            super(message);
        }

        public ReseauException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    String connecter(String identifiant, String motDePasse) throws ReseauException, Refus;
    void deconnecter(String session) throws ReseauException;
    Profil profil(String session) throws ReseauException, Refus;
    List<Profil> etudiants(String session) throws ReseauException, Refus;
    Releve consulter(String session, String matricule) throws ReseauException, Refus;
    void enregistrer(String session, String matricule, String module, String note, long version)
            throws ReseauException, Refus;
}
