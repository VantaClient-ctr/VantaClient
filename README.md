# Vanta Client

Launcher Minecrafta: Java Edition napisany w całości w Ruście. Interfejs, tło i szklanka 3D są rysowane własnymi shaderami, bez przeglądarki w środku.

## Uruchomienie

- **Windows:** otwórz `vanta-client.exe`. Plik nie ma podpisu cyfrowego, więc SmartScreen może zapytać o zgodę.
- **Ze źródeł:** zainstaluj Rust 1.88 lub nowszy z rustup.rs, potem `cargo run --release`.
- **Plik .exe spod Linuksa:** `rustup target add x86_64-pc-windows-gnu`, zainstaluj `mingw-w64`, potem `cargo build --release --target x86_64-pc-windows-gnu`.

Wymagana jest karta graficzna z OpenGL 3.3.

## Co potrafi

- Pobiera dowolną wersję gry, pasującą Javę i Fabric prosto z oficjalnych serwerów, sprawdza sumy kontrolne.
- Osobne instancje: własna wersja, RAM, światy i mody.
- Szukanie i instalacja modów z Modrinth razem z zależnościami. „Zestaw FPS” dodaje Sodium, Lithium, FerriteCore, Entity Culling, ImmediatelyFast, ModernFix i Dynamic FPS, o ile mają wydanie dla danej wersji.
- Lista serwerów z liczbą graczy i pingiem, dołączanie jednym kliknięciem.
- Klient w grze dla 1.21.4 (folder `klient` na gałęzi `klient`): HUD do ułożenia myszką, tekst odtwarzanej piosenki w świecie gry, opis broni innego gracza, ukrywanie graczy, zoom, celownik, peleryna i cząsteczki. Menu jest pod prawym Shiftem.
- Muzyka: launcher odczytuje z systemu, co gra (Spotify, przeglądarka, VLC), a klient wysyła tytuł i wykonawcę do otwartej bazy LRCLIB, żeby pobrać tekst. Na Linuksie potrzebny jest `playerctl`. Czcionki Caveat, Playfair Display i Oswald są na licencji OFL, ikony Phosphor na licencji MIT.
- Konsola gry i pięć smaków napoju, które zmieniają kolor całego okna.

## Logowanie kontem Microsoft

Gracz klika „Zaloguj”, loguje się na stronie Microsoftu w przeglądarce i wraca do launchera. Launcher nie widzi hasła. Na Windows zapisany token szyfruje system (DPAPI). Bez konta gra uruchamia się w oficjalnym trybie demo.

Vanta uruchamia grę sama, oficjalny Minecraft Launcher nie jest potrzebny. Przed każdym startem odświeża konto. Bez internetu zagra ten, kto wcześniej zalogował się na konto z kupioną grą.

Numer aplikacji „VantaClient” u Microsoftu jest w pliku `microsoft-id.txt`. Nie jest tajny. Logowanie do Minecrafta działa dopiero po zgodzie Mojangu na ten numer: https://aka.ms/mce-reviewappid.

## Pliki

Dane leżą w `%APPDATA%\VantaClient` (Linux: `~/.local/share/VantaClient`). Zmienna `VANTA_HOME` wskazuje inne miejsce.

| Folder | Zawartość |
| --- | --- |
| `src/core` | pobieranie, instalacja, konto, mody, ping, start gry |
| `src/gfx` | shadery GLSL i ich obsługa |
| `src/ui` | ekrany i kontrolki |
| `assets` | logo (`logo.svg`), ikony, czcionki |
| `tests` | test całej ścieżki na lokalnej atrapie serwerów |

Testy: `cargo test`, a pełna ścieżka `cargo test -- --ignored` (Linux, potrzebne Python i JDK).

Czcionki Unbounded i Onest są na licencji SIL OFL (`assets/fonts`). Minecraft jest znakiem towarowym Mojang. Ten projekt nie jest powiązany z Mojang ani Microsoft.
