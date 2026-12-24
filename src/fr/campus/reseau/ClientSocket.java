package fr.campus.reseau;

import fr.campus.contrat.ServiceNotes;
import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.List;
import java.util.Objects;

/** Client TCP basé sur les sockets implémentant le contrat {@link ServiceNotes}. */
public final class ClientSocket implements ServiceNotes {
    private static final int DELAI_CONNEXION_MS = 5_000;
    private static final int DELAI_LECTURE_MS = 10_000;

    private final String hote;
    private final int port;

    public ClientSocket(String hote, int port) {
        this.hote = Objects.requireNonNull(hote, "L'hôte ne peut pas être nul.");
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Port socket invalide : " + port);
        }
        this.port = port;
    }

    /** Vérifie que le serveur socket répond avant de retourner le client. */
    public static ClientSocket connecter(String hote, int port) throws ReseauException {
        ClientSocket client = new ClientSocket(hote, port);
        client.appelerSansRefus(ProtocoleSocket.OP_PING, null);
        return client;
    }

    @Override
    public String connecter(String identifiant, String motDePasse) throws ReseauException, Refus {
        return appeler(ProtocoleSocket.OP_CONNECTER, sortie -> {
            ProtocoleSocket.ecrireChaine(sortie, identifiant);
            ProtocoleSocket.ecrireChaine(sortie, motDePasse);
        }, ProtocoleSocket::lireChaine);
    }

    @Override
    public void deconnecter(String session) throws ReseauException {
        appelerSansRefus(ProtocoleSocket.OP_DECONNECTER,
                sortie -> ProtocoleSocket.ecrireChaine(sortie, session));
    }

    @Override
    public Profil profil(String session) throws ReseauException, Refus {
        return appeler(ProtocoleSocket.OP_PROFIL,
                sortie -> ProtocoleSocket.ecrireChaine(sortie, session),
                ProtocoleSocket::lireProfil);
    }

    @Override
    public List<Profil> etudiants(String session) throws ReseauException, Refus {
        return appeler(ProtocoleSocket.OP_ETUDIANTS,
                sortie -> ProtocoleSocket.ecrireChaine(sortie, session),
                ProtocoleSocket::lireListeProfils);
    }

    @Override
    public Releve consulter(String session, String matricule) throws ReseauException, Refus {
        return appeler(ProtocoleSocket.OP_CONSULTER, sortie -> {
            ProtocoleSocket.ecrireChaine(sortie, session);
            ProtocoleSocket.ecrireChaine(sortie, matricule);
        }, ProtocoleSocket::lireReleve);
    }

    @Override
    public void enregistrer(String session, String matricule, String module, String note, long version)
            throws ReseauException, Refus {
        appeler(ProtocoleSocket.OP_ENREGISTRER, sortie -> {
            ProtocoleSocket.ecrireChaine(sortie, session);
            ProtocoleSocket.ecrireChaine(sortie, matricule);
            ProtocoleSocket.ecrireChaine(sortie, module);
            ProtocoleSocket.ecrireChaine(sortie, note);
            sortie.writeLong(version);
        }, null);
    }

    @FunctionalInterface
    private interface Redacteur {
        void ecrire(DataOutputStream sortie) throws IOException;
    }

    @FunctionalInterface
    private interface Lecteur<T> {
        T lire(DataInputStream entree) throws IOException;
    }

    private void appelerSansRefus(byte op, Redacteur redacteur) throws ReseauException {
        try {
            appeler(op, redacteur, null);
        } catch (Refus e) {
            throw new ReseauException("Refus inattendu du serveur.", e);
        }
    }

    private <T> T appeler(byte op, Redacteur redacteur, Lecteur<T> lecteur)
            throws ReseauException, Refus {
        try (Socket socket = new Socket()) {
            socket.setTcpNoDelay(true);
            socket.setSoTimeout(DELAI_LECTURE_MS);
            socket.connect(new InetSocketAddress(hote, port), DELAI_CONNEXION_MS);

            var sortie = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
            sortie.writeByte(op);
            if (redacteur != null) redacteur.ecrire(sortie);
            sortie.flush();

            var entree = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
            byte statut = entree.readByte();
            return switch (statut) {
                case ProtocoleSocket.STATUT_OK -> lecteur == null ? null : lecteur.lire(entree);
                case ProtocoleSocket.STATUT_REFUS -> throw new Refus(
                        Motif.valueOf(ProtocoleSocket.lireChaine(entree)),
                        ProtocoleSocket.lireChaine(entree));
                case ProtocoleSocket.STATUT_ERREUR -> throw new ReseauException(
                        ProtocoleSocket.lireChaine(entree));
                default -> throw new ReseauException("Réponse socket invalide : " + statut);
            };
        } catch (Refus | ReseauException e) {
            throw e;
        } catch (IllegalArgumentException | IOException e) {
            throw new ReseauException("Communication socket impossible avec " + hote + ":" + port, e);
        }
    }
}
