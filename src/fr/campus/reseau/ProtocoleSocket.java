package fr.campus.reseau;

import fr.campus.contrat.ServiceNotes;
import fr.campus.contrat.ServiceNotes.*;
import java.io.*;
import java.math.BigDecimal;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Protocole binaire TCP sur sockets pour les appels vers {@link ServiceNotes}. */
public final class ProtocoleSocket {
    public static final byte OP_PING = 0;
    public static final byte OP_CONNECTER = 1;
    public static final byte OP_DECONNECTER = 2;
    public static final byte OP_PROFIL = 3;
    public static final byte OP_ETUDIANTS = 4;
    public static final byte OP_CONSULTER = 5;
    public static final byte OP_ENREGISTRER = 6;

    public static final byte STATUT_OK = 0;
    public static final byte STATUT_REFUS = 1;
    public static final byte STATUT_ERREUR = 2;

    private static final int TAILLE_MAX_CHAINE = 1_048_576;
    private static final int TAILLE_MAX_LISTE = 100_000;
    private static final int DELAI_LECTURE_SERVEUR_MS = 30_000;

    private ProtocoleSocket() {}

    /** Traite séquentiellement les requêtes reçues sur une connexion client jusqu'à sa fermeture. */
    public static void traiterConnexion(Socket socket, ServiceNotes service) {
        try (socket) {
            socket.setTcpNoDelay(true);
            socket.setSoTimeout(DELAI_LECTURE_SERVEUR_MS);
            var entree = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
            var sortie = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
            while (true) {
                byte op;
                try {
                    op = entree.readByte();
                } catch (EOFException e) {
                    return;
                }
                executerRequete(op, entree, sortie, service);
                sortie.flush();
            }
        } catch (IOException e) {
            // Connexion interrompue ou expirée côté client : fermeture propre de la socket.
        }
    }

    private static void executerRequete(byte op, DataInputStream entree, DataOutputStream sortie,
                                        ServiceNotes service) throws IOException {
        // Lire tous les paramètres de la requête avant l'appel métier pour garder le flux synchronisé.
        switch (op) {
            case OP_PING -> executerAppel(sortie, () -> {
                sortie.writeByte(STATUT_OK);
            });
            case OP_CONNECTER -> {
                String identifiant = lireChaine(entree);
                String motDePasse = lireChaine(entree);
                executerAppel(sortie, () -> {
                    String jeton = service.connecter(identifiant, motDePasse);
                    sortie.writeByte(STATUT_OK);
                    ecrireChaine(sortie, jeton);
                });
            }
            case OP_DECONNECTER -> {
                String session = lireChaine(entree);
                executerAppel(sortie, () -> {
                    service.deconnecter(session);
                    sortie.writeByte(STATUT_OK);
                });
            }
            case OP_PROFIL -> {
                String session = lireChaine(entree);
                executerAppel(sortie, () -> {
                    Profil profil = service.profil(session);
                    sortie.writeByte(STATUT_OK);
                    ecrireProfil(sortie, profil);
                });
            }
            case OP_ETUDIANTS -> {
                String session = lireChaine(entree);
                executerAppel(sortie, () -> {
                    List<Profil> etudiants = service.etudiants(session);
                    sortie.writeByte(STATUT_OK);
                    ecrireListeProfils(sortie, etudiants);
                });
            }
            case OP_CONSULTER -> {
                String session = lireChaine(entree);
                String matricule = lireChaine(entree);
                executerAppel(sortie, () -> {
                    Releve releve = service.consulter(session, matricule);
                    sortie.writeByte(STATUT_OK);
                    ecrireReleve(sortie, releve);
                });
            }
            case OP_ENREGISTRER -> {
                String session = lireChaine(entree);
                String matricule = lireChaine(entree);
                String module = lireChaine(entree);
                String note = lireChaine(entree);
                long version = entree.readLong();
                executerAppel(sortie, () -> {
                    service.enregistrer(session, matricule, module, note, version);
                    sortie.writeByte(STATUT_OK);
                });
            }
            default -> {
                sortie.writeByte(STATUT_ERREUR);
                ecrireChaine(sortie, "Opération inconnue : " + op);
            }
        }
    }

    @FunctionalInterface
    private interface ActionServeur {
        void executer() throws IOException, Refus;
    }

    private static void executerAppel(DataOutputStream sortie, ActionServeur action) throws IOException {
        try {
            action.executer();
        } catch (Refus e) {
            sortie.writeByte(STATUT_REFUS);
            ecrireChaine(sortie, e.motif.name());
            ecrireChaine(sortie, e.getMessage());
        } catch (ReseauException e) {
            sortie.writeByte(STATUT_ERREUR);
            ecrireChaine(sortie, e.getMessage());
        } catch (RuntimeException e) {
            System.err.println("Erreur interne du service central : " + e);
            sortie.writeByte(STATUT_ERREUR);
            ecrireChaine(sortie, "Erreur interne du serveur central.");
        }
    }

    static void ecrireChaine(DataOutputStream sortie, String texte) throws IOException {
        if (texte == null) {
            sortie.writeInt(-1);
            return;
        }
        byte[] octets = texte.getBytes(StandardCharsets.UTF_8);
        sortie.writeInt(octets.length);
        sortie.write(octets);
    }

    static String lireChaine(DataInputStream entree) throws IOException {
        int taille = entree.readInt();
        if (taille == -1) return null;
        if (taille < 0 || taille > TAILLE_MAX_CHAINE) {
            throw new IOException("Taille de chaîne invalide : " + taille);
        }
        byte[] octets = entree.readNBytes(taille);
        if (octets.length != taille) {
            throw new EOFException("Flux réseau interrompu pendant la lecture d'une chaîne.");
        }
        return new String(octets, StandardCharsets.UTF_8);
    }

    private static void ecrireDecimal(DataOutputStream sortie, BigDecimal valeur) throws IOException {
        ecrireChaine(sortie, valeur == null ? null : valeur.toPlainString());
    }

    private static BigDecimal lireDecimal(DataInputStream entree) throws IOException {
        String texte = lireChaine(entree);
        try {
            return texte == null ? null : new BigDecimal(texte);
        } catch (NumberFormatException e) {
            throw new IOException("Nombre décimal invalide sur le flux réseau.", e);
        }
    }

    static void ecrireProfil(DataOutputStream sortie, Profil profil) throws IOException {
        ecrireChaine(sortie, profil.identifiant());
        ecrireChaine(sortie, profil.nom());
        sortie.writeBoolean(profil.administrateur());
        sortie.writeBoolean(profil.professeur());
        ecrireChaine(sortie, profil.matiereAutorisee());
    }

    static Profil lireProfil(DataInputStream entree) throws IOException {
        return new Profil(
                lireChaine(entree),
                lireChaine(entree),
                entree.readBoolean(),
                entree.readBoolean(),
                lireChaine(entree));
    }

    static void ecrireListeProfils(DataOutputStream sortie, List<Profil> profils) throws IOException {
        sortie.writeInt(profils.size());
        for (Profil profil : profils) {
            ecrireProfil(sortie, profil);
        }
    }

    static List<Profil> lireListeProfils(DataInputStream entree) throws IOException {
        int taille = entree.readInt();
        if (taille < 0 || taille > TAILLE_MAX_LISTE) {
            throw new IOException("Taille de liste invalide : " + taille);
        }
        List<Profil> profils = new ArrayList<>(taille);
        for (int i = 0; i < taille; i++) {
            profils.add(lireProfil(entree));
        }
        return List.copyOf(profils);
    }

    private static void ecrireMatiere(DataOutputStream sortie, Matiere matiere) throws IOException {
        ecrireChaine(sortie, matiere.code());
        ecrireChaine(sortie, matiere.libelle());
        sortie.writeInt(matiere.coefficient());
    }

    private static Matiere lireMatiere(DataInputStream entree) throws IOException {
        return new Matiere(lireChaine(entree), lireChaine(entree), entree.readInt());
    }

    private static void ecrireLigne(DataOutputStream sortie, Ligne ligne) throws IOException {
        ecrireMatiere(sortie, ligne.matiere());
        ecrireDecimal(sortie, ligne.note());
        sortie.writeLong(ligne.version());
    }

    private static Ligne lireLigne(DataInputStream entree) throws IOException {
        return new Ligne(lireMatiere(entree), lireDecimal(entree), entree.readLong());
    }

    static void ecrireReleve(DataOutputStream sortie, Releve releve) throws IOException {
        ecrireProfil(sortie, releve.etudiant());
        sortie.writeInt(releve.lignes().size());
        for (Ligne ligne : releve.lignes()) {
            ecrireLigne(sortie, ligne);
        }
        ecrireDecimal(sortie, releve.moyenne());
        sortie.writeInt(releve.publiees());
    }

    static Releve lireReleve(DataInputStream entree) throws IOException {
        Profil etudiant = lireProfil(entree);
        int taille = entree.readInt();
        if (taille < 0 || taille > TAILLE_MAX_LISTE) {
            throw new IOException("Taille de relevé invalide : " + taille);
        }
        List<Ligne> lignes = new ArrayList<>(taille);
        for (int i = 0; i < taille; i++) {
            lignes.add(lireLigne(entree));
        }
        BigDecimal moyenne = lireDecimal(entree);
        int publiees = entree.readInt();
        return new Releve(etudiant, List.copyOf(lignes), moyenne, publiees);
    }
}
