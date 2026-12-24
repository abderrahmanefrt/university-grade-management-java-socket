# Registre MIV — Gestion des notes et des résultats à distance (Version Sockets TCP)

Application Java par **sockets TCP** (`ServerSocket` / `Socket`) de gestion des notes pour le Master 2 Informatique Visuelle. Les étudiants consultent leur relevé en ligne ou en ligne de commande, les professeurs saisissent et corrigent les notes de leur matière, et la scolarité supervise l'ensemble des dossiers sur un serveur central.

## Lancer le projet

Sous Windows, ouvrir un terminal dans le dossier contenant `lancer.cmd` avec **JDK 21** (`java` et `javac` dans le `PATH`). Aucune dépendance externe n'est requise.

```powershell
.\lancer.cmd
```

Ouvrir ensuite [http://127.0.0.1:8080/](http://127.0.0.1:8080/) dès que le terminal affiche `Portail web`. Au premier démarrage, le serveur crée `donnees/notes.csv` à partir de `exemples/notes.csv` puis le recharge à chaque lancement.

## Comptes et matières

| Rôle | Identifiant | Mot de passe | Périmètre |
|---|---|---|---|
| Étudiant | `MIV001` | `Campus-Lina27` | Consultation de son propre relevé |
| Étudiant | `MIV002` | `Campus-Sami27` | Consultation de son propre relevé |
| Étudiant | `MIV003` | `Campus-Ines27` | Consultation de son propre relevé |
| Étudiants (autres) | `amine`, `chakib`, `abdou`, `meriem`, `soumia`, `houda`, `reda` | `<identifiant>123` (ex. `amine123`) | Consultation de leur propre relevé |
| Professeurs | `nabilabellili`, `mebtouche`, `larabi`, `sebai`, `dahmane`, `sahnoune` | `<identifiant>123` (ex. `larabi123`) | Consultation et saisie sur leur matière uniquement |
| Administration | `ADMIN` | `Scolarite-Demo27` | Gestion complète de tous les dossiers |

| Matière | Code | Coefficient | Professeur |
|---|---|---:|---|
| Programmation réseaux | `PR` | 3 | Nabila Bellili |
| Traitement et analyse d’images | `TAI` | 3 | Mme Mebtouche |
| Vision artificielle | `VA` | 2 | Larabi |
| Visualisation des données | `VD` | 3 | Sebai |
| Synthèse d’image | `SI` | 3 | Dahmane |
| Théorie des jeux | `TJ` | 3 | Sahnoune |

## Architecture

```text
Navigateur (étudiant, professeur, administration)
    │  HTTP sur TCP
    ▼
PortailWeb + Pages ───────────────┐
                                  ├── Sockets TCP ──> ServeurCentral -> ServiceCentral
Client CLI (étudiant, professeur) ┘                   authentification, sessions, autorisations
                                                          │
                                                          ▼
                                                    DepotNotes
                                               contrôle des versions, notes et moyenne
                                                          │ lecture / écriture UTF-8
                                                          ▼
                                                    donnees/notes.csv
```

- **Contrat** (`src/fr/campus/contrat/ServiceNotes.java`) : interface partagée entre le serveur central, le portail Web et le client CLI.
- **Couche réseau Sockets TCP** (`src/fr/campus/reseau/`) : `ProtocoleSocket` (protocole binaire UTF-8 sur flux `Socket`) et `ClientSocket` (proxy client TCP implémentant `ServiceNotes`).
- **Serveur central** (`src/fr/campus/central/`) : écoute via `ServerSocket` sur `127.0.0.1:9090` (configurable par `CAMPUS_SOCKET_PORT`), gestion des comptes, sessions, contrôle d'accès par rôle/matière, calcul de moyenne pondérée et persistance atomique dans `donnees/notes.csv` avec verrouillage optimiste (`version`).
- **Portail Web** (`src/fr/campus/web/`) : serveur HTTP intégré au JDK servant l'interface HTML/CSS/JS et traduisant les actions utilisateur en requêtes Socket vers le serveur central.
- **Client CLI** (`src/fr/campus/cli/ClientCli.java`) : client console interactif pour étudiant et professeur.

## Modes d'exécution

### Processus séparés (serveur Socket + portail Web + clients CLI)

Démarrer le serveur central dans un premier terminal :

```powershell
.\lancer.cmd central
```

Dans d'autres terminaux, lancer au choix le portail Web ou les clients CLI :

```powershell
.\lancer.cmd web
.\lancer.cmd etudiant
.\lancer.cmd professeur
```

### Accès depuis un autre poste sur le réseau local

Définir l'adresse IPv4 du serveur avant de démarrer le portail Web :

```powershell
$env:CAMPUS_HTTP_HOST = "192.168.1.25"
.\lancer.cmd web
```

## Format des données et règles de gestion

Chaque ligne de `donnees/notes.csv` associe un couple `(matricule, module)` à une note (de `0` à `20` inclus, au plus deux décimales) et un numéro de `version`.

- L'absence de ligne correspond à une note « En attente » (non comptabilisée dans la moyenne).
- Un `0` publié est comptabilisé dans la moyenne pondérée : `somme(note × coefficient) / somme(coefficients publiés)`.
- Toute modification avec un numéro de version obsolète est refusée afin d'éviter l'écrasement silencieux lors de saisies concurrentes.

## Tests

Les tests automatisés nécessitent **Python 3.10+** et **JDK 21** :

```powershell
python tests/verifier.py
```

Le script compile le projet, lance le serveur Socket, le portail Web et deux clients CLI sur des ports temporaires, puis vérifie l'authentification, les droits par rôle et par matière, la validation des notes, le calcul des moyennes, la gestion des conflits de version et la persistance après redémarrage.
