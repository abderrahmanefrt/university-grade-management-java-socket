@echo off
setlocal
cd /d "%~dp0"
set "MODE=%~1"
if not defined MODE set "MODE=tout"
if /i not "%MODE%"=="tout" if /i not "%MODE%"=="central" if /i not "%MODE%"=="web" if /i not "%MODE%"=="etudiant" if /i not "%MODE%"=="professeur" (
  echo Usage : lancer.cmd [tout^|central^|web^|etudiant^|professeur]
  exit /b 2
)
where javac >nul 2>nul || (echo Installez un JDK 21 avec javac dans le PATH. & exit /b 1)
if not exist "build\%MODE%" mkdir "build\%MODE%"
javac --release 21 -encoding UTF-8 -d "build\%MODE%" -sourcepath src src\fr\campus\Demarrer.java src\fr\campus\cli\ClientCli.java
if errorlevel 1 exit /b 1
if /i "%MODE%"=="etudiant" (
  java -cp "build\%MODE%" fr.campus.cli.ClientCli etudiant
  if errorlevel 1 exit /b 1
  exit /b 0
)
if /i "%MODE%"=="professeur" (
  java -cp "build\%MODE%" fr.campus.cli.ClientCli professeur
  if errorlevel 1 exit /b 1
  exit /b 0
)
java -cp "build\%MODE%" fr.campus.Demarrer %MODE%
exit /b %errorlevel%
