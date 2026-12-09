@echo off
chcp 65001 >nul
echo ===============================================
echo   AutoFarm 1.21.11 - budowanie .jar
echo   Wymagana Java 21 (JDK) - np. Adoptium Temurin 21
echo ===============================================
call gradlew.bat build --no-daemon
if errorlevel 1 (
  echo.
  echo BLAD budowania - skopiuj log i wyslij.
  pause
  exit /b 1
)
echo.
echo GOTOWE! Plik jar jest w folderze build\libs\
echo Wrzuc autofarm-1.0.0.jar do .minecraft\mods razem z Fabric API.
explorer build\libs
pause
