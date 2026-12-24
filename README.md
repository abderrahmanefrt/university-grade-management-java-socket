# MIV Register — Remote Grade and Results Management (TCP Sockets Version)

Java application built on **TCP sockets** (`ServerSocket` / `Socket`) for managing grades in the Master 2 Visual Computing program (*Informatique Visuelle*, MIV). Students view their transcript online or from the command line, professors enter and correct grades for their own subject, and the registrar's office oversees all records on a central server.

## Running the project

On Windows, open a terminal in the folder containing `lancer.cmd` with **JDK 21** (`java` and `javac` in the `PATH`). No external dependencies are required.

```powershell
.\lancer.cmd
```

Then open [http://127.0.0.1:8080/](http://127.0.0.1:8080/) once the terminal displays `Portail web`. On first startup, the server creates `donnees/notes.csv` from `exemples/notes.csv`, then reloads it on every launch.

## Accounts and subjects

| Role | Username | Password | Scope |
|---|---|---|---|
| Student | `MIV001` | `Campus-Lina27` | View own transcript |
| Student | `MIV002` | `Campus-Sami27` | View own transcript |
| Student | `MIV003` | `Campus-Ines27` | View own transcript |
| Students (others) | `amine`, `chakib`, `abdou`, `meriem`, `soumia`, `houda`, `reda` | `<username>123` (e.g. `amine123`) | View own transcript |
| Professors | `nabilabellili`, `mebtouche`, `larabi`, `sebai`, `dahmane`, `sahnoune` | `<username>123` (e.g. `larabi123`) | View and enter grades for their own subject only |
| Administration | `ADMIN` | `Scolarite-Demo27` | Full management of all records |

| Subject | Code | Coefficient | Professor |
|---|---|---:|---|
| Network Programming | `PR` | 3 | Nabila Bellili |
| Image Processing and Analysis | `TAI` | 3 | Mme Mebtouche |
| Computer Vision | `VA` | 2 | Larabi |
| Data Visualization | `VD` | 3 | Sebai |
| Image Synthesis | `SI` | 3 | Dahmane |
| Game Theory | `TJ` | 3 | Sahnoune |

## Architecture

```text
Browser (student, professor, administration)
    │  HTTP over TCP
    ▼
PortailWeb + Pages ───────────────┐
                                  ├── TCP sockets ──> ServeurCentral -> ServiceCentral
CLI client (student, professor) ──┘                   authentication, sessions, permissions
                                                          │
                                                          ▼
                                                    DepotNotes
                                               version control, grades and average
                                                          │ UTF-8 read / write
                                                          ▼
                                                    donnees/notes.csv
```

- **Contract** (`src/fr/campus/contrat/ServiceNotes.java`): interface shared by the central server, the web portal and the CLI client.
- **TCP socket network layer** (`src/fr/campus/reseau/`): `ProtocoleSocket` (binary UTF-8 protocol over `Socket` streams) and `ClientSocket` (TCP client proxy implementing `ServiceNotes`).
- **Central server** (`src/fr/campus/central/`): listens via `ServerSocket` on `127.0.0.1:9090` (configurable with `CAMPUS_SOCKET_PORT`) and handles accounts, sessions, access control by role/subject, weighted average calculation and atomic persistence to `donnees/notes.csv` with optimistic locking (`version`).
- **Web portal** (`src/fr/campus/web/`): the JDK's built-in HTTP server, serving the HTML/CSS/JS interface and translating user actions into socket requests to the central server.
- **CLI client** (`src/fr/campus/cli/ClientCli.java`): interactive console client for students and professors.

## Execution modes

### Separate processes (socket server + web portal + CLI clients)

Start the central server in a first terminal:

```powershell
.\lancer.cmd central
```

In other terminals, start the web portal or either CLI client, as needed:

```powershell
.\lancer.cmd web
.\lancer.cmd etudiant
.\lancer.cmd professeur
```

`etudiant` starts the student client and `professeur` the professor client.

### Access from another machine on the local network

Set the server's IPv4 address before starting the web portal:

```powershell
$env:CAMPUS_HTTP_HOST = "192.168.1.25"
.\lancer.cmd web
```

## Data format and business rules

Each line of `donnees/notes.csv` maps a `(matricule, module)` pair (student ID, subject) to a grade (from `0` to `20` inclusive, with at most two decimal places) and a `version` number.

- A missing line means the grade is "Pending" (*En attente*) and is not counted in the average.
- A published `0` is counted in the weighted average: `sum(grade × coefficient) / sum(published coefficients)`.
- Any change submitted with an outdated version number is rejected, to prevent silent overwrites when grades are entered concurrently.

## Tests

The automated tests require **Python 3.10+** and **JDK 21**:

```powershell
python tests/verifier.py
```

The script compiles the project, starts the socket server, the web portal and two CLI clients on temporary ports, then checks authentication, permissions by role and subject, grade validation, average calculation, version conflict handling and persistence after a restart.
