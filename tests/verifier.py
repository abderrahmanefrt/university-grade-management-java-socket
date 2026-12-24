"""Parcours de bout en bout sur deux JVM via Sockets TCP, dans un dossier de données temporaire."""
from concurrent.futures import ThreadPoolExecutor
from contextlib import ExitStack
from http.client import HTTPConnection
from http.cookies import SimpleCookie
from pathlib import Path
from tempfile import TemporaryDirectory
from typing import NamedTuple
from urllib.parse import urlencode
import os
import socket
import subprocess
import time

RACINE = Path(__file__).resolve().parents[1]


def port_libre():
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        return sock.getsockname()[1]


def demarrer(mode, classes, env, dossier, pile):
    journal = dossier / f"{mode}-{time.monotonic_ns()}.log"
    sortie = pile.enter_context(journal.open("wb"))
    processus = subprocess.Popen(
        ["java", "-cp", str(classes), "fr.campus.Demarrer", mode],
        cwd=RACINE, env=env, stdout=sortie, stderr=subprocess.STDOUT,
    )
    pile.callback(arreter, processus)
    attendu = b"Service central Socket sur" if mode == "central" else b"Portail web"
    for _ in range(120):
        if processus.poll() is not None:
            raise RuntimeError(journal.read_text(errors="replace"))
        if attendu in journal.read_bytes():
            return processus
        time.sleep(.1)
    raise RuntimeError(f"Le processus {mode} ne répond pas.")


def attendre(journal, processus, texte):
    for _ in range(200):
        sortie = journal.read_bytes()
        if texte.encode("utf-8") in sortie:
            return sortie.decode("utf-8", errors="replace")
        if processus.poll() is not None:
            raise RuntimeError(sortie.decode("utf-8", errors="replace"))
        time.sleep(.05)
    raise RuntimeError(f"Le client n’a pas affiché {texte!r} : {journal.read_text(errors='replace')}")


def demarrer_cli(mode, classes, env, dossier, pile):
    journal = dossier / f"cli-{mode}-{time.monotonic_ns()}.log"
    sortie = pile.enter_context(journal.open("wb"))
    commande = (["cmd.exe", "/d", "/c", f"lancer.cmd {mode}"] if os.name == "nt"
                else ["java", "-cp", str(classes), "fr.campus.cli.ClientCli", mode])
    processus = subprocess.Popen(
        commande,
        cwd=RACINE, env=env, stdin=subprocess.PIPE, stdout=sortie, stderr=subprocess.STDOUT,
    )
    pile.callback(arreter, processus)
    attendre(journal, processus, "Identifiant : ")
    return processus, journal


def arreter(processus):
    if processus.poll() is None:
        processus.terminate()
        processus.wait(timeout=10)


class Reponse(NamedTuple):
    statut: int
    texte: str
    cookie: str | None


class Portail:
    def __init__(self, port):
        self.port = port

    def requete(self, chemin, statut, champs=None, session=None):
        connexion = HTTPConnection("127.0.0.1", self.port, timeout=6)
        entetes = {}
        corps = None
        if session:
            entetes["Cookie"] = f"campus_session={session}"
        if champs is not None:
            entetes.update({"Origin": f"http://127.0.0.1:{self.port}",
                            "Content-Type": "application/x-www-form-urlencoded"})
            corps = urlencode(champs)
        try:
            connexion.request("POST" if champs is not None else "GET", chemin, corps, entetes)
            reponse = connexion.getresponse()
            texte = reponse.read().decode("utf-8")
            attendus = (statut,) if isinstance(statut, int) else statut
            assert reponse.status in attendus, (chemin, reponse.status, attendus, texte[-500:])
            return Reponse(reponse.status, texte, reponse.getheader("Set-Cookie"))
        finally:
            connexion.close()

    def login(self, identifiant, mdp):
        reponse = self.requete("/connexion", 303, {"identifiant": identifiant, "motDePasse": mdp})
        return SimpleCookie(reponse.cookie)["campus_session"].value

    def note(self, session, valeur, version, statut):
        return self.requete("/notes", statut, {"etudiant": "MIV001", "module": "VA",
                             "note": valeur, "version": str(version)}, session)


def verifier():
    with TemporaryDirectory() as tmp, ExitStack() as pile:
        dossier = Path(tmp)
        classes = dossier / "classes"
        classes.mkdir()
        subprocess.run(["javac", "--release", "21", "-encoding", "UTF-8", "-d", str(classes),
                        "-sourcepath", "src", "src/fr/campus/Demarrer.java",
                        "src/fr/campus/cli/ClientCli.java",
                        "tests/VerifierDroits.java"], cwd=RACINE, check=True)
        port_socket, http = port_libre(), port_libre()
        while http == port_socket:
            http = port_libre()
        env = {**os.environ, "CAMPUS_HTTP_HOST": "127.0.0.1", "CAMPUS_HTTP_PORT": str(http),
               "CAMPUS_SOCKET_PORT": str(port_socket), "CAMPUS_NOTES": str(dossier / "notes.csv")}
        central = demarrer("central", classes, env, dossier, pile)
        demarrer("web", classes, env, dossier, pile)
        subprocess.run(["java", "-cp", str(classes), "VerifierDroits", str(port_socket)],
                       cwd=RACINE, env=env, check=True)
        web = Portail(http)
        web.requete("/", 200)
        web.requete("/style.css", 200)
        script = web.requete("/app.js", 200).texte
        assert "filtre-etudiants" in script and "filtre-notes" in script
        web.requete("/releve", 401)
        page_login = web.requete("/", 200).texte
        assert 'id="id"' in page_login and 'id="mdp"' in page_login
        web.requete("/connexion", 401, {"identifiant": "ADMIN", "motDePasse": "incorrect"})
        lina = web.login("miv001", "Campus-Lina27")
        ines = web.login("MIV003", "Campus-Ines27")
        admin = web.login("ADMIN", "Scolarite-Demo27")
        professeur = web.login("larabi", "larabi123")
        amine = web.login("amine", "amine123")
        assert "Amine" in web.requete("/releve", 200, session=amine).texte
        vue_prof = web.requete("/releve", 200, session=professeur).texte
        assert "Suivi de ma matière" in vue_prof and "Vision artificielle" in vue_prof
        assert "Programmation réseaux" not in vue_prof and 'id="filtre-etudiants"' in vue_prof
        web.requete("/saisie?etudiant=MIV001&module=PR", 403, session=professeur)
        web.requete("/notes", 403, {"etudiant": "AMINE", "module": "PR",
                                   "note": "12", "version": "0"}, session=professeur)
        web.requete("/saisie?etudiant=AMINE&module=VA", 200, session=professeur)
        web.requete("/notes", 303, {"etudiant": "AMINE", "module": "VA",
                                   "note": "15", "version": "0"}, session=professeur)
        releve_amine = web.requete("/releve", 200, session=amine).texte
        assert "<b>15</b>" in releve_amine and "Moyenne pondérée" in releve_amine
        releve = web.requete("/releve", 200, session=lina).texte
        assert "Lina Amrani" in releve and "15,25" in releve and "En attente" in releve
        assert 'id="filtre-matieres"' in releve and 'id="filtre-notes"' in releve
        assert all(matiere in releve for matiere in (
            "Visualisation des données", "Synthèse d’image", "Théorie des jeux"))
        assert "Informatique graphique" not in releve
        vide = web.requete("/releve", 200, session=ines).texte
        assert "<strong>En attente</strong>" in vide
        web.requete("/releve?etudiant=MIV002", 403, session=lina)
        web.requete("/saisie?etudiant=MIV001&module=VA", 403, session=lina)
        web.note(lina, "19", 0, 403)
        web.requete("/releve?etudiant=MIV002", 200, session=admin)
        saisie = web.requete("/saisie?etudiant=MIV001&module=VA", 200, session=admin).texte
        assert 'action="/notes"' in saisie and 'name="note"' in saisie
        assert 'name="etudiant"' in saisie and 'name="module"' in saisie and 'name="version"' in saisie
        for invalide in ("21", "-1", "12,345", "", "NaN"):
            web.note(admin, invalide, 0, 422)
        web.note(admin, "0", 0, 303)
        zero = web.requete("/releve", 200, session=lina).texte
        assert "11,44" in zero
        web.note(admin, "14,5", 1, 303)
        corrige = web.requete("/releve", 200, session=lina).texte
        assert "<b>14,5</b>" in corrige and "15,06" in corrige
        print("OK - Connexion, isolation des dossiers, ajout, correction et moyenne.")

        def concurrent(valeur):
            return web.note(admin, valeur, 2, (303, 409)).statut

        with ThreadPoolExecutor(max_workers=2) as clients:
            assert sorted(clients.map(concurrent, ["16", "17"])) == [303, 409]
        avant = web.requete("/releve", 200, session=lina).texte
        assert ("<b>16</b>" in avant) != ("<b>17</b>" in avant)
        web.requete("/deconnexion", 303, {}, admin)
        web.requete("/releve", 401, session=admin)
        arreter(central)
        web.requete("/releve", 503, session=lina)
        demarrer("central", classes, env, dossier, pile)
        web.requete("/releve", 401, session=lina)
        apres = web.requete("/releve", 200, session=web.login("MIV001", "Campus-Lina27")).texte
        assert avant == apres
        print("OK - Conflit concurrent, déconnexion, panne et persistance après redémarrage.")

        etudiant, journal_etudiant = demarrer_cli("etudiant", classes, env, dossier, pile)
        professeur, journal_professeur = demarrer_cli("professeur", classes, env, dossier, pile)
        etudiant.stdin.write(b"MIV001\nCampus-Lina27\n")
        etudiant.stdin.flush()
        attendre(journal_etudiant, etudiant, "MIV001)")
        professeur.stdin.write(b"larabi\nlarabi123\n")
        professeur.stdin.flush()
        attendre(journal_professeur, professeur, "LARABI)")
        assert etudiant.pid != professeur.pid
        assert etudiant.poll() is None and professeur.poll() is None

        etudiant.stdin.write("1\n".encode())
        etudiant.stdin.flush()
        sortie_etudiant = attendre(journal_etudiant, etudiant, "VA : ")
        assert "VA : 16/20" in sortie_etudiant or "VA : 17/20" in sortie_etudiant

        professeur.stdin.write(b"1\n")
        professeur.stdin.flush()
        sortie_professeur = attendre(journal_professeur, professeur, "MIV003 - ")
        assert "MEBTOUCHE -" not in sortie_professeur
        professeur.stdin.write(b"2\n")
        professeur.stdin.flush()
        attendre(journal_professeur, professeur, "Matricule de")
        professeur.stdin.write(b"MIV001\n")
        professeur.stdin.flush()
        attendre(journal_professeur, professeur, "Module : ")
        professeur.stdin.write(b"VA\n")
        professeur.stdin.flush()
        attendre(journal_professeur, professeur, "Note sur 20 : ")
        professeur.stdin.write(b"15\n")
        professeur.stdin.flush()
        attendre(journal_professeur, professeur, "MIV001 (VA).")

        etudiant.stdin.write(b"2\n")
        etudiant.stdin.flush()
        attendre(journal_etudiant, etudiant, "15,19/20")
        etudiant.stdin.write(b"1\n")
        etudiant.stdin.flush()
        sortie_etudiant = attendre(journal_etudiant, etudiant, "VA : 15/20")
        assert "15,19/20" in sortie_etudiant

        etudiant.stdin.write(b"0\n")
        professeur.stdin.write(b"0\n")
        etudiant.stdin.flush()
        professeur.stdin.flush()
        assert etudiant.wait(timeout=10) == 0
        assert professeur.wait(timeout=10) == 0
        print("OK - Deux clients CLI Java simultanés et notes synchronisées via le serveur Socket.")


if __name__ == "__main__":
    verifier()
