package fr.campus.central;

import fr.campus.reseau.ProtocoleSocket;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ServeurCentral {
    private static ServiceCentral service;
    private static ServerSocket serveur;
    private static ExecutorService executeur;

    public static void demarrer(int port, Path fichier) throws Exception {
        service = new ServiceCentral(new DepotNotes(fichier, Path.of("exemples", "notes.csv")));
        serveur = new ServerSocket(port, 50, InetAddress.getByName("127.0.0.1"));
        executeur = Executors.newCachedThreadPool(tache -> {
            Thread fil = new Thread(tache);
            fil.setDaemon(true);
            fil.setName("client-socket-" + fil.threadId());
            return fil;
        });
        Thread accepteur = new Thread(() -> accepterClients(), "serveur-central-socket");
        accepteur.start();
        System.out.println("Service central Socket sur 127.0.0.1:" + port + " | " + fichier.toAbsolutePath());
    }

    private static void accepterClients() {
        while (!serveur.isClosed()) {
            try {
                Socket client = serveur.accept();
                executeur.execute(() -> ProtocoleSocket.traiterConnexion(client, service));
            } catch (IOException e) {
                if (!serveur.isClosed()) {
                    System.err.println("Erreur lors de l'acceptation d'une socket : " + e.getMessage());
                }
            }
        }
    }
}
