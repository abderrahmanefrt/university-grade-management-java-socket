import fr.campus.contrat.ServiceNotes;
import fr.campus.contrat.ServiceNotes.Motif;
import fr.campus.contrat.ServiceNotes.Refus;
import fr.campus.reseau.ClientSocket;

public final class VerifierDroits {
    @FunctionalInterface
    private interface Operation {
        void executer() throws Exception;
    }

    public static void main(String[] args) throws Exception {
        ServiceNotes service = ClientSocket.connecter("127.0.0.1", Integer.parseInt(args[0]));
        String[][] professeurs = {
            {"larabi", "VA"}, {"sebai", "VD"}, {"nabilabellili", "PR"},
            {"dahmane", "SI"}, {"sahnoune", "TJ"}, {"mebtouche", "TAI"}
        };
        for (String[] professeur : professeurs) {
            String session = service.connecter(professeur[0], professeur[0] + "123");
            try {
                var profil = service.profil(session);
                if (!profil.professeur() || !professeur[1].equals(profil.matiereAutorisee()))
                    throw new AssertionError("Mauvaise affectation pour " + professeur[0]);
                if (service.etudiants(session).size() != 10)
                    throw new AssertionError("La liste des étudiants est incomplète.");
                var releve = service.consulter(session, "amine");
                if (releve.lignes().size() != 1
                        || !professeur[1].equals(releve.lignes().get(0).matiere().code())
                        || releve.moyenne() != null)
                    throw new AssertionError("Le relevé professeur n’est pas limité à sa matière.");
                String autreMatiere = professeur[1].equals("TJ") ? "PR" : "TJ";
                refuser(Motif.INTERDIT, () -> service.enregistrer(
                        session, "AMINE", autreMatiere, "12", 0));
            } finally {
                service.deconnecter(session);
            }
        }

        String sessionEtudiant = service.connecter("amine", "amine123");
        try {
            refuser(Motif.INTERDIT, () -> service.etudiants(sessionEtudiant));
            refuser(Motif.INTERDIT, () -> service.enregistrer(
                    sessionEtudiant, "AMINE", "VA", "12", 0));
            if (!"AMINE".equals(service.consulter(sessionEtudiant, "AMINE")
                    .etudiant().identifiant()))
                throw new AssertionError("L’étudiant ne peut pas consulter son propre relevé.");
        } finally {
            service.deconnecter(sessionEtudiant);
        }
        System.out.println("OK - Comptes, affectations et autorisations par matière.");
    }

    private static void refuser(Motif attendu, Operation operation) throws Exception {
        try {
            operation.executer();
            throw new AssertionError("L’opération aurait dû être refusée : " + attendu);
        } catch (Refus refus) {
            if (refus.motif != attendu) throw refus;
        }
    }
}
