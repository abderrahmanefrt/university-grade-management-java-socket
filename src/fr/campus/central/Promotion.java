package fr.campus.central;

import fr.campus.contrat.ServiceNotes.Matiere;
import fr.campus.contrat.ServiceNotes.Profil;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

final class Promotion {
    private record Compte(Profil profil, String sel, String empreinte) {}
    private static final List<Compte> COMPTES = List.of(
        new Compte(new Profil("MIV001", "Lina Amrani", false),
            "c4a98d5931ad88dc84386ea998789ebe", "9124bc092775e847e671306a57485b9b44ff21b46baa06ef0d299e12552dc742"),
        new Compte(new Profil("MIV002", "Sami Haddad", false),
            "3a157554d727c9e832614676c78e25d7", "7a903485a63119d53b9cff2cd904842935f44ac2317b180996fbcc4d556fccbb"),
        new Compte(new Profil("MIV003", "Inès Rahmani", false),
            "f72fc7a50fc1d83a2f4acb7242fd5ec1", "41317239b5dccd9f3525174369f0aa92340ffb14e394381a1da1bb79450c17eb"),
        new Compte(new Profil("ADMIN", "Service de scolarité", true),
            "107cc2a2499b53ad5af28ae30d6803ba", "4c09816607ecd9fe2bd9c001144469b30a0d8caedfc7e0fb79686dbebf9b805c"),
        compte("AMINE", "Amine", "d3fdadccba1ec444d6d684221ee675eb", "c7b255f8072f13ebbc33bd097580f337c7c124c7e061371b35264e3c62fba8fb"),
        compte("CHAKIB", "Chakib", "bc4946680cc86e607a77b340d71d3a56", "2fc1d181b069b72914e90509fc3a13a21140029e26079e947c6c5431235aee9d"),
        compte("ABDOU", "Abdou", "586ac8a8234f68a603708a8d0c733adf", "87c8549bff1490b853fabf203aaaf3b0541f809b34222f793c797f6caba9424d"),
        compte("MERIEM", "Meriem", "36d83545da4dd65efb1b9d2871d85a01", "070012164510c623b3b72e0068c378d58807cc2c6a24daf2a4d2e631069602be"),
        compte("SOUMIA", "Soumia", "5d223a822a364832680134dea1003173", "72452af11483fe1c8def3722e0ad2ce97852f83376edc5d4c233baf4a232c333"),
        compte("HOUDA", "Houda", "7e22160c80f24f610990877271067f69", "dcbd5f16b4f233c88cbe16cab374b544614a4f52ce01b388b19d6c361008964b"),
        compte("REDA", "Reda", "aeffca22a401e9121bda21abb23274e2", "7a101c66a1cf3a775ee64c3fa02581e99dbd549a34ab673fdcbf1cd32002b1f4"),
        professeur("LARABI", "Larabi", "VA", "659ff0725f955f07551371d618c4e9f1", "218a19b842a11317b0738422bbab73632aa1a3da2815688b6105d9fb6b0c9c1a"),
        professeur("SEBAI", "Sebai", "VD", "f108aaa26dfdbcd762264e08d668291b", "25f92edb6c271daa13683ae78eecefbce8db2d71bb7665315c8ff231601ef61c"),
        professeur("NABILABELLILI", "Nabila Bellili", "PR", "685077c86228a600af738d5c1355c753", "e69f9493be1fd514a96389efbb154172b25bba0bb03e96d2fd703bbb757bcef8"),
        professeur("DAHMANE", "Dahmane", "SI", "fcfca35206e4afcdb2ba864d097a008e", "df87d2e186514b9ed221c61bce0c95d092affde8ea4668dff5d20d6642d37e05"),
        professeur("SAHNOUNE", "Sahnoune", "TJ", "1f733051d3e175a8c83b3e3135d59016", "c5eb43f9285bae1ce14bab4c9b686d21b88cdaa8f9a11bdf1fd2a830f785884b"),
        professeur("MEBTOUCHE", "Mme Mebtouche", "TAI", "1332758e064dd4136d7a7abc4cd9dc8f", "a451ef9a8cca935024237a74a8747fb99033ec92308ab25aaf876656510bf6bf")
    );
    static final List<Profil> ETUDIANTS = COMPTES.stream().map(Compte::profil)
            .filter(p -> !p.peutGererNotes()).toList();
    static final List<Matiere> MATIERES = List.of(
        new Matiere("PR", "Programmation réseaux", 3),
        new Matiere("TAI", "Traitement et analyse d’images", 3),
        new Matiere("VA", "Vision artificielle", 2),
        new Matiere("VD", "Visualisation des données", 3),
        new Matiere("SI", "Synthèse d’image", 3),
        new Matiere("TJ", "Théorie des jeux", 3)
    );

    private static Compte compte(String id, String nom, String sel, String empreinte) {
        return new Compte(new Profil(id, nom, false), sel, empreinte);
    }

    private static Compte professeur(String id, String nom, String module, String sel, String empreinte) {
        return new Compte(new Profil(id, nom, false, true, module), sel, empreinte);
    }

    static Profil authentifier(String id, String motDePasse) throws GeneralSecurityException {
        if (id == null || motDePasse == null || motDePasse.length() > 256) return null;
        String identifiant = id.strip().toUpperCase(Locale.ROOT);
        Compte compte = COMPTES.stream().filter(c -> c.profil.identifiant().equals(identifiant))
                .findFirst().orElse(COMPTES.get(0));
        HexFormat hex = HexFormat.of();
        PBEKeySpec spec = new PBEKeySpec(motDePasse.toCharArray(), hex.parseHex(compte.sel), 120000, 256);
        try {
            byte[] valeur = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            boolean valide = MessageDigest.isEqual(valeur, hex.parseHex(compte.empreinte));
            return valide && compte.profil.identifiant().equals(identifiant) ? compte.profil : null;
        } finally {
            spec.clearPassword();
        }
    }
}
