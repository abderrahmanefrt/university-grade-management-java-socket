package fr.campus.central;

import fr.campus.contrat.ServiceNotes.*;
import java.io.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.*;
import java.util.*;

/** Le serveur central est le seul propriétaire du fichier. */
final class DepotNotes {
    private record Cle(String matricule, String module) {}
    private record Valeur(BigDecimal note, long version) {}
    private static final String ENTETE = "matricule;module;note;version";
    private final Path fichier;
    private Map<Cle, Valeur> valeurs = new LinkedHashMap<>();

    DepotNotes(Path fichier, Path exemple) throws IOException {
        this.fichier = fichier.toAbsolutePath();
        Files.createDirectories(this.fichier.getParent());
        boolean initialiser = Files.notExists(this.fichier);
        try (var lecteur = Files.newBufferedReader(initialiser ? exemple : this.fichier)) {
            if (!ENTETE.equals(lecteur.readLine())) throw new IOException("En-tête CSV incorrect.");
            for (String ligne; (ligne = lecteur.readLine()) != null;) {
                String[] c = ligne.split(";", -1);
                if (c.length != 4) throw new IOException("Ligne CSV incomplète.");
                etudiant(c[0]);
                matiere(c[1]);
                var valeur = new Valeur(lireNote(c[2]), Long.parseLong(c[3]));
                if (valeur.version < 1 || valeurs.put(new Cle(c[0], c[1]), valeur) != null)
                    throw new IOException("Version ou doublon incorrect dans le CSV.");
            }
        } catch (Refus | NumberFormatException e) {
            throw new IOException("Données de notes incorrectes.", e);
        }
        if (initialiser) sauvegarder(valeurs);
    }

    private static Profil etudiant(String id) throws Refus {
        String matricule = id == null ? "" : id.strip().toUpperCase(Locale.ROOT);
        return Promotion.ETUDIANTS.stream().filter(p -> p.identifiant().equals(matricule)).findFirst()
                .orElseThrow(() -> new Refus(Motif.INTROUVABLE, "Étudiant introuvable."));
    }

    private static Matiere matiere(String code) throws Refus {
        return Promotion.MATIERES.stream().filter(m -> m.code().equals(code)).findFirst()
                .orElseThrow(() -> new Refus(Motif.INTROUVABLE, "Module introuvable."));
    }

    private static BigDecimal lireNote(String texte) throws Refus {
        if (texte != null && texte.strip().matches("[0-9]{1,2}([.,][0-9]{1,2})?")) {
            var note = new BigDecimal(texte.strip().replace(',', '.'));
            if (note.compareTo(BigDecimal.valueOf(20)) <= 0) return note;
        }
        throw new Refus(Motif.NOTE_INVALIDE, "Saisissez une note entre 0 et 20, avec deux décimales au maximum.");
    }

    synchronized Releve consulter(String id) throws Refus {
        Profil profil = etudiant(id);
        String matricule = profil.identifiant();
        List<Ligne> lignes = new ArrayList<>();
        BigDecimal somme = BigDecimal.ZERO;
        int coefficients = 0, publiees = 0;
        for (Matiere m : Promotion.MATIERES) {
            Valeur valeur = valeurs.get(new Cle(matricule, m.code()));
            if (valeur == null) {
                lignes.add(new Ligne(m, null, 0));
            } else {
                lignes.add(new Ligne(m, valeur.note, valeur.version));
                somme = somme.add(valeur.note.multiply(BigDecimal.valueOf(m.coefficient())));
                coefficients += m.coefficient();
                publiees++;
            }
        }
        BigDecimal moyenne = coefficients == 0 ? null
                : somme.divide(BigDecimal.valueOf(coefficients), 2, RoundingMode.HALF_UP);
        return new Releve(profil, lignes, moyenne, publiees);
    }

    synchronized void enregistrer(String id, String code, String texte, long version) throws Refus, IOException {
        String matricule = etudiant(id).identifiant();
        matiere(code);
        BigDecimal note = lireNote(texte);
        Cle cle = new Cle(matricule, code);
        Valeur ancienne = valeurs.get(cle);
        long actuelle = ancienne == null ? 0 : ancienne.version;
        if (actuelle != version) throw new Refus(Motif.CONFLIT,
                "Ce résultat a changé depuis l’ouverture du formulaire. Relisez la note actuelle avant de confirmer.");
        var suivantes = new LinkedHashMap<>(valeurs);
        suivantes.put(cle, new Valeur(note, actuelle + 1));
        sauvegarder(suivantes);
        valeurs = suivantes;
    }

    private void sauvegarder(Map<Cle, Valeur> contenu) throws IOException {
        Path temporaire = Files.createTempFile(fichier.getParent(), "notes-", ".tmp");
        try {
            try (var sortie = Files.newBufferedWriter(temporaire)) {
                sortie.write(ENTETE);
                sortie.newLine();
                for (var entree : contenu.entrySet()) {
                    Cle c = entree.getKey();
                    Valeur v = entree.getValue();
                    sortie.write(String.join(";", c.matricule, c.module, v.note.toPlainString(), Long.toString(v.version)));
                    sortie.newLine();
                }
            }
            Files.move(temporaire, fichier, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporaire);
        }
    }
}
