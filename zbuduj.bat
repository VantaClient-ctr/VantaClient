@echo off
chcp 65001 >nul
cd /d "%~dp0"
where cargo >nul 2>nul
if errorlevel 1 (
  echo Nie znaleziono Rusta. Zainstaluj go z https://rustup.rs i uruchom ten plik ponownie.
  pause
  exit /b 1
)
echo Buduję Vanta Client. Za pierwszym razem potrwa to kilka minut.
cargo build --release --target-dir target
if errorlevel 1 (
  echo.
  echo Budowanie nie powiodło się. Skopiuj tekst powyżej i wklej go do czatu.
  pause
  exit /b 1
)
copy /y "target\release\vanta-client.exe" "vanta-client.exe" >nul
if errorlevel 1 (
  echo Nie mogę podmienić vanta-client.exe. Zamknij launcher i uruchom ten plik ponownie.
  pause
  exit /b 1
)
echo Gotowe: vanta-client.exe
start "" "vanta-client.exe"
