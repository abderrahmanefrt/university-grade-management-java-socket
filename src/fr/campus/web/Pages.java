package fr.campus.web;

import fr.campus.contrat.ServiceNotes.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

/** Vues HTML rendues sur le serveur. Tous les formulaires fonctionnent sans JavaScript. */
final class Pages {
    private Pages() {}

    private static String h(Object valeur) {
        if (valeur == null) return "";
        return valeur.toString().replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static String nombre(BigDecimal valeur) {
        return valeur == null ? "—" : valeur.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private static String icon(String name) {
        String path = switch (name) {
            case "grid" -> "M3 3h7v7H3zM14 3h7v7h-7zM14 14h7v7h-7zM3 14h7v7H3z";
            case "users" -> "M16 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2m6-10a4 4 0 1 0 0-8 4 4 0 0 0 0 8zm7-7.8a4 4 0 0 1 0 7.6M20 15a4 4 0 0 1 2 3.5V21";
            case "book" -> "M4 19.5A2.5 2.5 0 0 1 6.5 17H20M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z";
            case "chart" -> "M3 3v18h18M18 17V9m-5 8V5m-5 12v-4";
            case "search" -> "M11 19a8 8 0 1 0 0-16 8 8 0 0 0 0 16zm10 2-4.4-4.4";
            case "logout" -> "M10 17l5-5-5-5m5 5H3m9-9h6a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-6";
            case "arrow" -> "M5 12h14m-7-7 7 7-7 7";
            case "spark" -> "m12 3 1.9 5.8L20 11l-6.1 2.2L12 19l-1.9-5.8L4 11l6.1-2.2L12 3zm7 12 .9 2.1L22 18l-2.1.9L19 21l-.9-2.1L16 18l2.1-.9L19 15z";
            case "shield" -> "M12 22s8-4 8-11V5l-8-3-8 3v6c0 7 8 11 8 11zm-3-11 2 2 4-4";
            default -> "";
        };
        return "<svg class=\"icon\" viewBox=\"0 0 24 24\" aria-hidden=\"true\" focusable=\"false\">"
                + "<path d=\"" + path + "\"/></svg>";
    }

    private static String page(String titre, Profil profil, String corps) {
        if (profil == null) {
            return """
                <!doctype html><html lang="fr"><head><meta charset="utf-8">
                <meta name="viewport" content="width=device-width,initial-scale=1">
                <meta name="theme-color" content="#101b33">
                <title>%s · Registre MIV</title><link rel="stylesheet" href="/style.css">
                <script src="/app.js" defer></script></head><body class="auth-page">
                <a class="skip" href="#contenu">Aller au contenu</a>
                <header class="auth-header"><a class="brand" href="/" aria-label="Registre MIV, accueil">
                <span class="brand-mark" aria-hidden="true">M</span><span class="brand-name">Campus<span> MIV</span></span></a>
                <span class="auth-header-note">Portail académique sécurisé</span></header>
                <main id="contenu" class="auth-main" tabindex="-1">%s</main>
                <footer class="auth-footer"><span>© Registre MIV · Master 2 Informatique visuelle</span>
                <span>Année universitaire 2026–2027</span></footer>
                </body></html>""".formatted(h(titre), corps);
        }

        boolean admin = profil.administrateur();
        boolean teacher = profil.professeur();
        String role = admin ? "Administration" : teacher ? "Professeur" : "Espace étudiant";
        String first = profil.nom().isBlank() ? "U" : profil.nom().substring(0, 1).toUpperCase(Locale.ROOT);
        String navigation = admin ? """
            <p class="nav-label">ESPACE DE TRAVAIL</p>
            <a class="nav-link active" href="/releve">%s<span>Vue d’ensemble</span></a>
            <a class="nav-link" href="#etudiants">%s<span>Étudiants</span></a>
            <a class="nav-link" href="#resultats">%s<span>Gestion des notes</span></a>
            """ : teacher ? """
            <p class="nav-label">ESPACE PROFESSEUR</p>
            <a class="nav-link active" href="/releve">%s<span>Vue d’ensemble</span></a>
            <a class="nav-link" href="#etudiants">%s<span>Étudiants</span></a>
            <a class="nav-link" href="#resultats">%s<span>Ma matière</span></a>
            """ : """
            <p class="nav-label">MON ESPACE</p>
            <a class="nav-link active" href="/releve">%s<span>Vue d’ensemble</span></a>
            <a class="nav-link" href="#resultats">%s<span>Mon relevé</span></a>
            <a class="nav-link" href="#progression">%s<span>Ma progression</span></a>
            """;
        navigation = navigation.formatted(icon("grid"), icon(admin || teacher ? "users" : "book"),
                icon(admin ? "book" : teacher ? "chart" : "chart"));

        return """
            <!doctype html><html lang="fr"><head><meta charset="utf-8">
            <meta name="viewport" content="width=device-width,initial-scale=1">
            <meta name="theme-color" content="#101b33">
            <title>%s · Registre MIV</title><link rel="stylesheet" href="/style.css">
            <script src="/app.js" defer></script></head><body class="app-page">
            <a class="skip" href="#contenu">Aller au contenu</a>
            <div class="app-shell">
              <aside class="sidebar">
                <a class="brand side-brand" href="/" aria-label="Registre MIV, accueil">
                  <span class="brand-mark" aria-hidden="true">M</span><span class="brand-name">Campus<span> MIV</span></span>
                </a>
                <div class="sidebar-campus"><span class="campus-dot"></span> MASTER INFORMATIQUE VISUELLE</div>
                <nav class="side-nav" aria-label="Navigation principale">%s</nav>
                <div class="sidebar-bottom">
                  <div class="sidebar-help">%s<div><strong>Besoin d’aide ?</strong><span>Contactez la scolarité</span></div></div>
                  <span class="sidebar-year">Année 2026–2027</span>
                </div>
              </aside>
              <div class="app-main">
                <header class="topbar">
                  <div class="topbar-context"><span class="mobile-brand"><span class="brand-mark" aria-hidden="true">M</span> MIV</span>
                    <span class="breadcrumb">Portail académique <b>/</b> %s</span></div>
                  <div class="account">
                    <span class="avatar" aria-hidden="true">%s</span>
                    <span class="account-details"><strong>%s</strong><small>%s</small></span>
                    <form method="post" action="/deconnexion" aria-label="Déconnexion">
                      <button class="logout" type="submit">%s<span>Déconnexion</span></button>
                    </form>
                  </div>
                </header>
                <main id="contenu" class="content" tabindex="-1">%s</main>
                <footer class="site-footer"><span>Registre MIV <b>·</b> Plateforme académique</span>
                  <span>Données actualisées en temps réel</span></footer>
              </div>
            </div></body></html>""".formatted(
                h(titre), navigation, icon("shield"), h(titre), first,
                h(profil.nom()), h(role), icon("logout"), corps);
    }

    private static String alerte(String message) {
        return message.isEmpty() ? "" : "<p class=\"alert\" role=\"alert\">" + h(message) + "</p>";
    }

    static String connexion(String message, String identifiant) {
        return page("Connexion", null, """
            <div class="login-grid">
              <section class="login-hero" aria-labelledby="titre-accueil">
                <div class="hero-brand"><span class="hero-seal" aria-hidden="true">M</span>
                  <span>MASTER INFORMATIQUE VISUELLE<small>UNIVERSITÉ · ESPACE NUMÉRIQUE</small></span></div>
                <div class="hero-copy"><p class="kicker light">Votre parcours, en un regard</p>
                  <h1 id="titre-accueil">Le savoir<br>en <em>mouvement.</em></h1>
                  <p>Un espace unique pour suivre vos résultats et accompagner chaque étape de votre parcours universitaire.</p>
                </div>
                <div class="hero-art" aria-hidden="true"><span></span><span></span><span></span><span></span></div>
                <div class="hero-meta"><span>SESSION UNIVERSITAIRE</span><strong>2026 — 2027</strong>
                  <span class="hero-meta-right">MASTER 2 · INFORMATIQUE VISUELLE</span></div>
              </section>
              <section class="login-panel" aria-labelledby="titre-connexion">
                <div class="login-panel-inner">
                  <span class="login-icon">%s</span><p class="kicker">Espace sécurisé</p>
                  <h2 id="titre-connexion">Bon retour.</h2>
                        <p class="login-intro">Connectez-vous pour accéder à votre espace académique.</p>%s
                  <form method="post" action="/connexion" class="login-form">
                    <label for="id">Identifiant</label>
                    <input id="id" name="identifiant" value="%s" autocomplete="username" maxlength="40" required placeholder="Ex. MIV001">
                    <label for="mdp">Mot de passe</label>
                    <input id="mdp" name="motDePasse" type="password" autocomplete="current-password" maxlength="256" required placeholder="Votre mot de passe">
                    <button class="primary full" type="submit">Se connecter %s</button>
                  </form>
                  <div class="login-assurance">%s<span>Vos informations restent protégées.</span></div>
                  <details class="demo-access"><summary>Comptes de démonstration</summary>
                    <p>Étudiante · <code>MIV001</code><br>Mot de passe · <code>Campus-Lina27</code></p>
                    <p>Scolarité · <code>ADMIN</code><br>Mot de passe · <code>Scolarite-Demo27</code></p>
                    <p>Professeur · <code>larabi</code><br>Mot de passe · <code>larabi123</code> · Vision artificielle</p>
                    <p>Les autres comptes professeur utilisent leur identifiant suivi de <code>123</code>.</p>
                  </details>
                </div>
              </section>
            </div>""".formatted(icon("spark"), alerte(message), h(identifiant), icon("arrow"),
                icon("shield")));
    }

    private static String stat(String iconName, String label, String valeur, String detail, String style) {
        return """
            <article class="stat-card %s"><span class="stat-icon">%s</span>
              <div><p>%s</p><strong>%s</strong><small>%s</small></div>
            </article>""".formatted(style, icon(iconName), label, valeur, detail);
    }

    static String tableau(Profil profil, Releve releve, List<Profil> etudiants, boolean succes) {
        boolean admin = profil.administrateur();
        boolean teacher = profil.professeur();
        boolean gestion = admin || teacher;
        String titre = admin ? "Gestion des notes" : teacher ? "Suivi de ma matière" : "Mon relevé de notes";
        int attente = releve.lignes().size() - releve.publiees();
        var corps = new StringBuilder("""
            <section class="page-heading">
              <div><p class="kicker">%s <span>·</span> Semestre 1</p>
                <h1>%s</h1><p class="page-subtitle">Master 2 Informatique visuelle <span>—</span> Année 2026–2027</p>
              </div>
              <span class="session-pill"><span></span> Année en cours</span>
            </section>""".formatted(admin ? "ESPACE SCOLARITÉ" : teacher ? "ESPACE PROFESSEUR" : "ESPACE ÉTUDIANT", titre));
        if (succes) corps.append("<p class=\"success\" role=\"status\">")
                .append(icon("spark")).append("<span>La note a été enregistrée. Le relevé est à jour.</span></p>");

        corps.append("<section class=\"stats-grid\" aria-label=\"Indicateurs du relevé\">");
        if (admin) {
            corps.append(stat("users", "Étudiants inscrits", Integer.toString(etudiants.size()),
                    "Dossiers dans la promotion", "stat-blue"));
        } else if (teacher) {
            Ligne ligne = releve.lignes().get(0);
            corps.append(stat("book", "Matière enseignée", h(ligne.matiere().code()),
                    h(ligne.matiere().libelle()), "stat-blue"));
        } else {
            corps.append(stat("chart", "Moyenne pondérée",
                    releve.moyenne() == null ? "En attente" : nombre(releve.moyenne()) + " <small>/ 20</small>",
                    "Sur les matières évaluées", "stat-blue"));
        }
        corps.append(stat("book", teacher ? "Notes dans ma matière" : "Notes publiées",
                releve.publiees() + " <small>/ " + releve.lignes().size() + "</small>",
                teacher ? "Pour l’étudiant sélectionné" : "Résultats disponibles", "stat-teal"));
        corps.append(stat("spark", admin ? "Moyenne du dossier" : teacher ? "Note du dossier" : "Matières en attente",
                admin ? (releve.moyenne() == null ? "—" : nombre(releve.moyenne()) + " <small>/ 20</small>")
                        : teacher ? (releve.lignes().get(0).note() == null ? "En attente"
                                : nombre(releve.lignes().get(0).note()) + " <small>/ 20</small>")
                        : Integer.toString(attente),
                admin ? "Étudiant sélectionné" : teacher ? "Dans votre matière" : "À venir", "stat-lilac"));
        corps.append("</section>");

        if (gestion) {
            corps.append("<section class=\"dashboard-grid admin-grid\">")
                    .append("<div class=\"panel roster-panel\" id=\"etudiants\">")
                    .append("<div class=\"panel-heading\"><div><p class=\"kicker\">")
                    .append(teacher ? "MES ÉTUDIANTS" : "PROMOTION")
                    .append("</p><h2>Étudiants</h2></div>")
                    .append("<span class=\"count-pill\">").append(etudiants.size()).append(" dossiers</span></div>")
                    .append("<label class=\"search-field\" for=\"filtre-etudiants\">").append(icon("search"))
                    .append("<input id=\"filtre-etudiants\" type=\"search\" placeholder=\"Rechercher un étudiant\" autocomplete=\"off\">")
                    .append("</label><div class=\"student-list\" id=\"liste-etudiants\" role=\"list\">");
            for (Profil etudiant : etudiants) {
                boolean selectionne = etudiant.equals(releve.etudiant());
                corps.append("<a class=\"student-item").append(selectionne ? " selected" : "")
                        .append("\" role=\"listitem\" href=\"/releve?etudiant=")
                        .append(h(etudiant.identifiant())).append("\" data-student-search=\"")
                        .append(h(etudiant.nom() + " " + etudiant.identifiant())).append("\"")
                        .append(selectionne ? " aria-current=\"page\"" : "").append(">")
                        .append("<span class=\"student-avatar\">")
                        .append(h(etudiant.nom().substring(0, 1).toUpperCase(Locale.ROOT))).append("</span>")
                        .append("<span class=\"student-item-text\"><strong>").append(h(etudiant.nom()))
                        .append("</strong><small>").append(h(etudiant.identifiant())).append("</small></span>")
                        .append(selectionne ? "<span class=\"current-tag\">ACTUEL</span>" : icon("arrow"))
                        .append("</a>");
            }
            corps.append("</div><p class=\"empty-state\" id=\"aucun-etudiant\" hidden>Aucun étudiant ne correspond à la recherche.</p>")
                    .append("<form class=\"picker\" method=\"get\" action=\"/releve\"><label for=\"etudiant\">Accès direct au dossier</label>")
                    .append("<div><select id=\"etudiant\" name=\"etudiant\">");
            for (Profil etudiant : etudiants) {
                corps.append("<option value=\"").append(h(etudiant.identifiant())).append("\"")
                        .append(etudiant.equals(releve.etudiant()) ? " selected" : "").append(">")
                        .append(h(etudiant.nom())).append(" · ").append(h(etudiant.identifiant())).append("</option>");
            }
            corps.append("</select><button class=\"secondary\" type=\"submit\">Ouvrir</button></div></form></div>")
                    .append("<section class=\"panel chart-panel\" id=\"progression\">")
                    .append("<div class=\"panel-heading\"><div><p class=\"kicker\">")
                    .append(teacher ? "SUIVI DE MA MATIÈRE" : "SUIVI ACADÉMIQUE")
                    .append("</p><h2>").append(teacher ? "Évaluation de l’étudiant" : "Progression du dossier")
                    .append("</h2></div>")
                    .append(icon("chart")).append("</div><p class=\"chart-owner\">")
                    .append(h(releve.etudiant().nom())).append(" <span>·</span> ")
                    .append(h(releve.etudiant().identifiant())).append("</p>")
                    .append(graphique(releve)).append("</section></section>");
        } else {
            corps.append("<section class=\"dashboard-grid student-grid\"><section class=\"panel chart-panel\" id=\"progression\">")
                    .append("<div class=\"panel-heading\"><div><p class=\"kicker\">VOTRE SEMESTRE</p><h2>Progression académique</h2></div>")
                    .append(icon("chart")).append("</div><p class=\"chart-owner\">Vos résultats, matière par matière</p>")
                    .append(graphique(releve)).append("</section>")
                    .append("<aside class=\"panel student-note-panel\"><span class=\"note-orb\">")
                    .append(icon("spark")).append("</span><p class=\"kicker\">À RETENIR</p><h2>")
                    .append(releve.moyenne() == null ? "Votre parcours commence ici." : "Continuez sur cette lancée.")
                    .append("</h2><p>Votre moyenne est calculée à partir des coefficients des matières publiées.")
                    .append("</p><div class=\"note-divider\"></div><span class=\"note-meta\">")
                    .append(releve.publiees()).append(" matière(s) évaluée(s) sur ")
                    .append(releve.lignes().size()).append("</span></aside></section>");
        }

        corps.append("<section class=\"panel results-panel\" id=\"resultats\">")
                .append("<div class=\"table-toolbar\"><div><p class=\"kicker\">RELEVÉ DE NOTES</p>")
                .append("<h2>").append(admin ? "Résultats de l’étudiant" : teacher ? "Évaluation de votre matière" : "Résultats par matière")
                .append("</h2><p class=\"panel-subtitle\">")
                .append(teacher ? "Cette vue est limitée à la matière qui vous est attribuée."
                        : "Consultez les évaluations du semestre en cours.")
                .append("</p></div>")
                .append("<div class=\"table-filters\"><label class=\"search-field compact\" for=\"filtre-matieres\">")
                .append(icon("search")).append("<input id=\"filtre-matieres\" type=\"search\" placeholder=\"Rechercher une matière\" autocomplete=\"off\"></label>")
                .append("<label class=\"filter-select\" for=\"filtre-notes\"><span class=\"sr\">Filtrer les résultats</span>")
                .append("<select id=\"filtre-notes\"><option value=\"all\">Toutes les notes</option>")
                .append("<option value=\"published\">Publiées</option><option value=\"pending\">En attente</option></select></label></div></div>")
                .append("<div class=\"table-scroll\" tabindex=\"0\" role=\"region\" aria-label=\"Tableau des résultats\">")
                .append("<table><caption class=\"sr\">Notes du premier semestre pour ")
                .append(h(releve.etudiant().nom())).append("</caption><thead><tr>")
                .append("<th scope=\"col\">Matière</th><th scope=\"col\">Coefficient</th>")
                .append("<th scope=\"col\">Note sur 20</th><th scope=\"col\">État</th>")
                .append(gestion ? "<th scope=\"col\">Action</th>" : "")
                .append("</tr></thead><tbody>");
        for (Ligne ligne : releve.lignes()) {
            Matiere matiere = ligne.matiere();
            boolean publiee = ligne.note() != null;
            String data = h(matiere.code() + " " + matiere.libelle());
            String note = publiee ? "<b>" + nombre(ligne.note()) + "</b>" : "<span class=\"pending\">En attente</span>";
            corps.append("<tr data-note-state=\"").append(publiee ? "published" : "pending")
                    .append("\" data-note-search=\"").append(data).append("\">")
                    .append("<th scope=\"row\"><span class=\"code\">").append(h(matiere.code()))
                    .append("</span><span class=\"subject-name\">").append(h(matiere.libelle())).append("</span></th>")
                    .append("<td><span class=\"coefficient\">").append(matiere.coefficient()).append("</span></td>")
                    .append("<td class=\"grade-value\">").append(note).append("</td><td>")
                    .append(publiee ? "<span class=\"status-pill published\">Publié</span>"
                            : "<span class=\"status-pill pending-status\">En attente</span>").append("</td>");
            if (gestion) {
                corps.append("<td><a class=\"table-action\" href=\"/saisie?etudiant=")
                        .append(h(releve.etudiant().identifiant())).append("&amp;module=")
                        .append(h(matiere.code())).append("\">")
                        .append(publiee ? "Modifier" : "Saisir")
                        .append("<span class=\"sr\"> la note de ").append(h(matiere.libelle())).append("</span>")
                        .append(icon("arrow")).append("</a></td>");
            }
            corps.append("</tr>");
        }
        corps.append("</tbody></table><p class=\"empty-state\" id=\"aucun-resultat\" hidden>Aucun résultat ne correspond à ces filtres.</p>")
                .append("</div><div class=\"table-footnote\"><span>")
                .append(icon("shield")).append(" La moyenne utilise les coefficients des matières publiées.</span>")
                .append("<span>Échelle de notation : 0 à 20</span></div></section>");
        return page(titre, profil, corps.toString());
    }

    private static String graphique(Releve releve) {
        StringBuilder resultat = new StringBuilder("<div class=\"grade-chart\" role=\"list\" aria-label=\"Notes par matière\">");
        for (Ligne ligne : releve.lignes()) {
            String label = h(ligne.matiere().code() + " · " + ligne.matiere().libelle());
            resultat.append("<div class=\"chart-row\" role=\"listitem\"><div class=\"chart-label\"><span>")
                    .append(label).append("</span><strong>")
                    .append(ligne.note() == null ? "—" : nombre(ligne.note()) + "<small>/20</small>")
                    .append("</strong></div>");
            if (ligne.note() == null) {
                resultat.append("<progress class=\"grade-progress pending-progress\" max=\"20\" value=\"0\" aria-label=\"")
                        .append(label).append(" : en attente\">0</progress>");
            } else {
                resultat.append("<progress class=\"grade-progress\" max=\"20\" value=\"")
                        .append(ligne.note().toPlainString()).append("\" aria-label=\"")
                        .append(label).append(" : ").append(nombre(ligne.note())).append(" sur 20\">")
                        .append(ligne.note().toPlainString()).append("</progress>");
            }
            resultat.append("</div>");
        }
        return resultat.append("</div>").toString();
    }

    static String saisie(Profil profil, Releve releve, Ligne ligne, String saisie, String erreur) {
        String id = h(releve.etudiant().identifiant());
        String espace = profil.professeur() ? "ESPACE PROFESSEUR" : "ESPACE SCOLARITÉ";
        String titre = ligne.note() == null ? "Saisir une note" : "Modifier une note";
        String contenu = """
            <section class="page-heading">
              <div><p class="kicker">%s <span>·</span> SEMESTRE 1</p>
                <h1>%s</h1><p class="page-subtitle">Mise à jour du dossier de l’étudiant.</p></div>
              <a class="back-link" href="/releve?etudiant=%s">%s Retour au relevé</a>
            </section>
            <section class="editor-layout">
              <div class="panel edit-card">
                <div class="edit-subject"><span class="subject-code">%s</span><div>
                  <p class="kicker">MATIÈRE</p><h2>%s</h2><span>Coefficient %d</span>
                </div></div>
                <div class="current-grade"><span>Note actuelle</span><strong>%s</strong></div>%s
                <form method="post" action="/notes" class="grade-form">
                  <input type="hidden" name="etudiant" value="%s"><input type="hidden" name="module" value="%s">
                  <input type="hidden" name="version" value="%d">
                  <label for="note">Nouvelle note <span>sur 20</span></label>
                  <input id="note" name="note" value="%s" inputmode="decimal" maxlength="5" required aria-describedby="aide-note">
                  <p id="aide-note" class="field-hint">Saisissez une valeur de 0 à 20, avec au plus deux décimales.</p>
                  <div class="actions"><button class="primary" type="submit">Enregistrer la note %s</button>
                    <a href="/releve?etudiant=%s">Annuler</a></div>
                </form>
              </div>
              <aside class="panel editor-aside"><span class="note-orb">%s</span><p class="kicker">SÉCURITÉ DES DONNÉES</p>
                <h2>Une modification maîtrisée.</h2>
                <p>La version du relevé est vérifiée à l’enregistrement afin d’éviter l’écrasement d’une correction récente.</p>
                <div class="note-divider"></div><span class="note-meta">Dossier · %s</span>
              </aside>
            </section>""".formatted(espace, titre, id, icon("arrow"), h(ligne.matiere().code()),
                h(ligne.matiere().libelle()), ligne.matiere().coefficient(),
                ligne.note() == null ? "En attente" : nombre(ligne.note()) + " / 20", alerte(erreur),
                id, h(ligne.matiere().code()), ligne.version(), h(saisie), icon("arrow"), id,
                icon("shield"), h(releve.etudiant().nom()));
        return page(titre, profil, contenu);
    }

    static String erreur(String message) {
        return page("Demande interrompue", null, """
            <section class="error-card"><span class="error-mark">%s</span>
              <p class="kicker">DEMANDE INTERROMPUE</p><h1>Une erreur est survenue.</h1>
              %s<a class="primary error-link" href="/">Revenir au portail %s</a>
            </section>""".formatted(icon("shield"), alerte(message), icon("arrow")));
    }
}
