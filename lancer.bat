@echo off
REM Lance la simulation. Necessite Java 17 ou plus recent.
REM On cherche d'abord un JDK recent installe (Oracle ou Adoptium), sinon le "java" du PATH.
set "JAVA_EXE=java"
for /d %%D in ("%ProgramFiles%\Java\jdk-1*" "%ProgramFiles%\Java\jdk-2*" "%ProgramFiles%\Eclipse Adoptium\jdk-*") do set "JAVA_EXE=%%D\bin\java.exe"
"%JAVA_EXE%" -jar "%~dp0RapidColis.jar"
if errorlevel 1 (
  echo.
  echo Echec du lancement. Il faut Java 17 ou plus : https://adoptium.net
  pause
)
