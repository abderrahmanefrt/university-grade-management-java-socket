package fr.campus;

import fr.campus.central.ServeurCentral;
import fr.campus.web.PortailWeb;
import java.nio.file.Path;

public final class Demarrer {
    public static void main(String[] args) {
        try {
            String mode = args.length == 0 ? "tout" : args[0];
            if (!mode.equals("tout") && !mode.equals("central") && !mode.equals("web"))
                throw new IllegalArgumentException("Mode attendu : tout, central ou web.");
            int portSocket = Integer.parseInt(System.getenv().getOrDefault("CAMPUS_SOCKET_PORT", "9090"));
            if (!mode.equals("web")) {
                var fichier = Path.of(System.getenv().getOrDefault("CAMPUS_NOTES", "donnees/notes.csv"));
                ServeurCentral.demarrer(portSocket, fichier);
            }
            if (!mode.equals("central")) {
                String adresse = System.getenv().getOrDefault("CAMPUS_HTTP_HOST", "127.0.0.1");
                int port = Integer.parseInt(System.getenv().getOrDefault("CAMPUS_HTTP_PORT", "8080"));
                new PortailWeb(portSocket).demarrer(adresse, port);
            }
        } catch (Exception e) {
            System.err.println("Démarrage impossible : " + e);
            System.exit(1);
        }
    }
}
