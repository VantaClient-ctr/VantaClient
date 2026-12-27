package pl.vanta.client;

import pl.vanta.client.gui.Icon;

import java.util.List;

/** Spis wszystkiego, co można włączyć w menu. */
public record Feature(String id, String name, String about, String icon, int tab, boolean start, List<Setting> settings) {
    public static final int HUD = 0, MUSIC = 1, FIGHT = 2, SELF = 3, WORLD = 4, SKIN = 5, PLAYERS = 6, SPEED = 7;
    public static final String[] TABS = {"Ekran", "Muzyka", "Walka", "Postać", "Świat", "Wygląd gry", "Gracze", "Wydajność"};
    public static final String[] TAB_ICONS = {Icon.MONITOR, Icon.MUSIC_NOTES, Icon.SWORD, Icon.PERSON_ARMS_SPREAD, Icon.SUN_HORIZON, Icon.PALETTE, Icon.USERS_THREE, Icon.ROCKET_LAUNCH};
    public static final String[] TAB_ABOUT = {"Informacje podczas gry", "Piosenka i jej tekst", "Celownik i efekty trafień", "Efekty na Tobie, widzisz je tylko Ty",
        "Niebo, pogoda i światło", "Menu, przyciski i kolory", "Inni gracze i serwery", "Więcej FPS"};

    private static final String[] SHAPES = {"Iskry", "Gwiazdki", "Serca", "Płatki", "Śnieżynki", "Kostki lodu"};

    public static final Setting
        HUE = Setting.slider("flavor.hue", "Barwa", 0, 360, 5, "°", 340),
        HUE_SAT = Setting.slider("flavor.sat", "Nasycenie", 0.1f, 1, 0.05f, "", 0.7f),
        PANEL = Setting.choice("panel.style", "Tło", 0, "Szkło", "Kolorowe", "Pasek z boku", "Bez tła"),
        PANEL_ALPHA = Setting.slider("panel.alpha", "Krycie tła", 0.1f, 1, 0.05f, "", 0.85f),
        PANEL_ROUND = Setting.slider("panel.round", "Zaokrąglenie", 0, 9, 1, "", 6),
        PANEL_TEXT = Setting.color("panel.text", "Kolor tekstu", 1),
        KEYS_COLOR = Setting.color("keys.color", "Kolor wciśnięcia", 0),
        KEYS_MOUSE = Setting.toggle("keys.mouse", "Przyciski myszy i CPS", true),
        KEYS_SPACE = Setting.toggle("keys.space", "Spacja", true),
        CROSS_SHAPE = Setting.choice("cross.shape", "Kształt", 0, "Krzyżyk", "Bez górnego ramienia", "Kółko", "Kropka", "Ukośny"),
        CROSS_COLOR = Setting.color("cross.color", "Kolor", 0),
        CROSS_SIZE = Setting.slider("cross.size", "Długość ramion", 1, 14, 1, "", 5),
        CROSS_GAP = Setting.slider("cross.gap", "Przerwa w środku", 0, 10, 1, "", 3),
        CROSS_WIDTH = Setting.slider("cross.width", "Grubość", 1, 4, 0.5f, "", 1),
        CROSS_DOT = Setting.toggle("cross.dot", "Kropka w środku", false),
        CROSS_EDGE = Setting.toggle("cross.edge", "Ciemny obrys", true),
        CROSS_MOVE = Setting.toggle("cross.move", "Rozszerza się w ruchu", false),
        CROSS_ENEMY = Setting.toggle("cross.enemy", "Czerwony na celu", true),
        MARK_COLOR = Setting.color("mark.color", "Kolor", 1),
        MARK_SIZE = Setting.slider("mark.size", "Wielkość", 2, 10, 1, "", 5),
        ZOOM = Setting.slider("zoom.factor", "Zbliżenie na start", 2, 10, 0.5f, "x", 4),
        LORE_WORD = Setting.text("lore.word", "Szukane słowo", "dodatkowe obrażenia"),
        LORE_FULL = Setting.toggle("lore.full", "Cały opis przedmiotu", false),
        LORE_RANGE = Setting.slider("lore.range", "Zasięg", 4, 32, 1, " bl.", 16),
        NPC_WORDS = Setting.text("npc.words", "Nazwy NPC", "UPDATE, KOWAL, KLIKNIJ"),
        TRAIL_STYLE = Setting.choice("trail.style", "Styl", 0, "Wstążka", "Iskry", "Gwiazdki", "Serca", "Płatki", "Śnieżynki", "Kostki lodu"),
        TRAIL_COLOR = Setting.color("trail.color", "Kolor", 0),
        TRAIL_SIZE = Setting.slider("trail.size", "Wielkość", 0.4f, 2, 0.1f, "", 1),
        TRAIL_TIME = Setting.slider("trail.time", "Długość", 0.3f, 3, 0.1f, " s", 1.1f),
        HITS_SHAPE = Setting.choice("hits.shape", "Kształt", 0, SHAPES),
        HITS_COLOR = Setting.color("hits.color", "Kolor", 0),
        HITS_COUNT = Setting.slider("hits.count", "Ile sztuk", 4, 60, 2, "", 18),
        HITS_SIZE = Setting.slider("hits.size", "Wielkość", 0.4f, 3, 0.1f, "", 1),
        HITS_POWER = Setting.slider("hits.power", "Siła rozrzutu", 0.3f, 3, 0.1f, "", 1),
        HITS_FALL = Setting.toggle("hits.fall", "Spadają na ziemię", true),
        WAVE_COLOR = Setting.color("wave.color", "Kolor", 0),
        WAVE_SIZE = Setting.slider("wave.size", "Wielkość", 0.5f, 3, 0.1f, "", 1.2f),
        HURT_COLOR = Setting.color("hurt.color", "Kolor", 0),
        HURT_POWER = Setting.slider("hurt.power", "Siła", 0.1f, 0.9f, 0.05f, "", 0.45f),
        SHAKE = Setting.slider("shake.power", "Ile zostaje", 0, 1, 0.1f, "", 0),
        HALO_STYLE = Setting.choice("halo.style", "Styl", 0, "Pierścień", "Podwójna", "Z gwiazdkami"),
        HALO_COLOR = Setting.color("halo.color", "Kolor", 4),
        HALO_SIZE = Setting.slider("halo.size", "Wielkość", 0.5f, 2, 0.1f, "", 1),
        HALO_HEIGHT = Setting.slider("halo.height", "Wysokość", 0, 0.8f, 0.05f, "", 0.25f),
        HAT_COLOR = Setting.color("hat.color", "Kolor", 0),
        HAT_SIZE = Setting.slider("hat.size", "Szerokość", 0.4f, 1.2f, 0.05f, "", 0.7f),
        HAT_TALL = Setting.slider("hat.tall", "Wysokość", 0.1f, 0.8f, 0.05f, "", 0.32f),
        HAT_ALPHA = Setting.slider("hat.alpha", "Krycie", 0.2f, 1, 0.1f, "", 0.7f),
        WING_STYLE = Setting.choice("wing.style", "Styl", 0, "Pióra", "Motyl"),
        WING_COLOR = Setting.color("wing.color", "Kolor przy ciele", 1),
        WING_TIP = Setting.color("wing.tip", "Kolor końców", 0),
        WING_SIZE = Setting.slider("wing.size", "Wielkość", 0.5f, 2, 0.1f, "", 1.2f),
        WING_SPEED = Setting.slider("wing.speed", "Szybkość machania", 0, 3, 0.1f, "", 1),
        ORBIT_SHAPE = Setting.choice("orbit.shape", "Co krąży", 0, SHAPES),
        ORBIT_COLOR = Setting.color("orbit.color", "Kolor", 0),
        ORBIT_COUNT = Setting.slider("orbit.count", "Ile sztuk", 1, 8, 1, "", 3),
        ORBIT_SPEED = Setting.slider("orbit.speed", "Szybkość", 0.2f, 3, 0.1f, "", 1),
        ORBIT_TAIL = Setting.toggle("orbit.tail", "Ogon komety", true),
        FEET_COLOR = Setting.color("feet.color", "Kolor", 0),
        FEET_SIZE = Setting.slider("feet.size", "Wielkość", 0.5f, 3, 0.1f, "", 1.1f),
        JUMP_COLOR = Setting.color("jump.color", "Kolor", 0),
        JUMP_SIZE = Setting.slider("jump.size", "Wielkość", 0.5f, 3, 0.1f, "", 1.3f),
        CAPE = Setting.choice("cape.look", "Wzór", 0, "Szklanka", "Fale", "Duże logo", "Nocne niebo"),
        ARM_X = Setting.slider("arm.x", "W bok", -1, 1, 0.05f, "", 0),
        ARM_Y = Setting.slider("arm.y", "W górę", -1, 1, 0.05f, "", 0),
        ARM_Z = Setting.slider("arm.z", "Do przodu", -1, 1, 0.05f, "", 0),
        ARM_SIZE = Setting.slider("arm.size", "Wielkość", 0.3f, 2, 0.05f, "", 0.85f),
        ARM_TURN = Setting.slider("arm.turn", "Obrót", -90, 90, 5, "°", 0),
        SWING = Setting.slider("swing.time", "Szybkość", 0.3f, 2, 0.1f, "x", 0.6f),
        TIME = Setting.slider("time.hour", "Godzina", 0, 23.5f, 0.5f, "", 18),
        TIME_RUN = Setting.toggle("time.run", "Czas płynie szybko", false),
        WEATHER = Setting.choice("weather.kind", "Pogoda", 0, "Zawsze słońce", "Deszcz", "Śnieg", "Burza"),
        SKY_COLOR = Setting.color("sky.color", "Niebo", 0),
        FOG_COLOR = Setting.color("sky.fog", "Horyzont", 0),
        SKY_POWER = Setting.slider("sky.power", "Siła koloru", 0.1f, 1, 0.05f, "", 0.5f),
        AIR_KIND = Setting.choice("air.kind", "Co lata", 0, "Świetliki", "Płatki wiśni", "Śnieg", "Iskry ognia", "Gwiazdki", "Serca"),
        AIR_COLOR = Setting.color("air.color", "Kolor", 0),
        AIR_COUNT = Setting.slider("air.count", "Ile sztuk", 20, 400, 20, "", 140),
        AIR_SIZE = Setting.slider("air.size", "Wielkość", 0.4f, 3, 0.1f, "", 1),
        AIR_WIND = Setting.slider("air.wind", "Wiatr", 0, 2, 0.1f, "", 0.5f),
        LINE_COLOR = Setting.color("line.color", "Kolor krawędzi", 0),
        LINE_WIDTH = Setting.slider("line.width", "Grubość", 0.5f, 5, 0.5f, "", 2),
        LINE_FILL = Setting.slider("line.fill", "Wypełnienie", 0, 0.6f, 0.05f, "", 0.15f),
        LINE_SMOOTH = Setting.toggle("line.smooth", "Płynnie przeskakuje", true),
        BREAK_SHAPE = Setting.choice("break.shape", "Kształt", 1, SHAPES),
        BREAK_COLOR = Setting.color("break.color", "Kolor", 0),
        BREAK_COUNT = Setting.slider("break.count", "Ile sztuk", 4, 60, 2, "", 20),
        FIRE = Setting.slider("fire.low", "Obniżenie", 0.1f, 0.6f, 0.05f, "", 0.3f),
        BLUR = Setting.slider("blur.power", "Siła", 0.1f, 0.9f, 0.05f, "", 0.45f),
        VIGNETTE_COLOR = Setting.color("vignette.color", "Kolor", 10),
        VIGNETTE_POWER = Setting.slider("vignette.power", "Siła", 0.1f, 1, 0.05f, "", 0.5f),
        LOW_HP = Setting.slider("low.hp", "Od ilu serc", 1, 9, 1, "", 4),
        BAR_COLOR = Setting.color("bar.color", "Kolor wyboru", 0),
        BAR_SMOOTH = Setting.toggle("bar.smooth", "Płynne przesuwanie", true),
        AUTO_FPS = Setting.slider("auto.fps", "Pilnuj FPS", 30, 240, 10, "", 100),
        FAR_MOBS = Setting.slider("far.mobs", "Zwierzęta i potwory", 16, 128, 4, " bl.", 56),
        FAR_ITEMS = Setting.slider("far.items", "Przedmioty na ziemi", 8, 64, 4, " bl.", 24),
        FAR_DECOR = Setting.slider("far.decor", "Ramki, stojaki, obrazy", 8, 64, 4, " bl.", 28),
        FAR_BLOCKS = Setting.slider("far.blocks", "Zasięg", 12, 64, 4, " bl.", 32),
        DUST = Setting.slider("dust.keep", "Ile zostaje", 0, 1, 0.05f, "", 0.35f),
        SOUND_KIND = Setting.choice("sound.kind", "Dźwięk", 0, "Kryształ", "Dzwonek", "Kulka doświadczenia", "Strzała", "Bas"),
        SOUND_LOUD = Setting.slider("sound.loud", "Głośność", 0.1f, 1, 0.05f, "", 0.6f),
        SOUND_RISE = Setting.toggle("sound.rise", "Wyżej z każdym trafieniem", true),
        KILL_KIND = Setting.choice("kill.kind", "Efekt", 0, "Słup światła", "Wybuch", "Uciekająca dusza"),
        KILL_COLOR = Setting.color("kill.color", "Kolor", 0),
        SWING_STYLE = Setting.choice("swing.style", "Ruch", 0, "Zwykły", "Pchnięcie", "Obrót", "Z góry", "Tylko drgnięcie"),
        PET_SIZE = Setting.slider("pet.size", "Wielkość", 0.4f, 2, 0.1f, "", 1),
        PET_SIDE = Setting.choice("pet.side", "Strona", 0, "Prawa", "Lewa"),
        WIDE = Setting.slider("wide.power", "Rozciągnięcie", 0.6f, 1.6f, 0.05f, "x", 1.2f),
        BACK = Setting.slider("back.far", "Odległość", 1.5f, 10, 0.5f, " bl.", 4),
        POINT_BEAM = Setting.toggle("point.beam", "Słup światła", true),
        POINT_SIZE = Setting.slider("point.size", "Wielkość napisu", 0.5f, 2, 0.1f, "", 1),
        ISLAND_SONG = Setting.toggle("island.song", "Piosenka, gdy coś gra", true),
        ISLAND_FPS = Setting.toggle("island.fps", "FPS", true),
        WORN_AT = Setting.slider("worn.at", "Ostrzegaj od", 1, 30, 1, "%", 10),
        TITLE_SIZE = Setting.slider("titles.size", "Wielkość", 0, 1, 0.1f, "x", 0.5f),
        MENU_SIZE = Setting.slider("menu.size", "Wielkość menu", 0.7f, 1, 0.05f, "x", 1),
        MENU_BLUR = Setting.toggle("menu.blur", "Rozmyte tło za menu", true),
        L_STYLE = Setting.choice("lyrics.style", "Styl", 1, "Cały wers", "Słowo po słowie", "Rozsypane"),
        L_FONT = Setting.choice("lyrics.font", "Czcionka", 1, "Onest", "Unbounded", "Caveat", "Playfair", "Oswald", "Minecraft"),
        L_COLOR = Setting.choice("lyrics.color", "Tryb koloru", 0, "Smak Vanty", "Ogień", "Ocean", "Zorza", "Złoto", "Biały", "Jednolity", "Gradient"),
        L_ONE = Setting.color("lyrics.one", "Kolor", 1),
        L_TWO = Setting.color("lyrics.two", "Drugi kolor gradientu", 8),
        L_ALPHA = Setting.slider("lyrics.alpha", "Widoczność", 0.1f, 1, 0.05f, "", 1),
        L_DEPTH = Setting.slider("lyrics.depth", "Grubość 3D", 0, 6, 1, "", 3),
        L_TURN = Setting.slider("lyrics.turn", "Obrót w bok", -60, 60, 5, "°", 0),
        L_TILT = Setting.slider("lyrics.tilt", "Przechylenie", -30, 30, 2, "°", 0),
        L_SMOOTH = Setting.slider("lyrics.smooth", "Szybkość podążania", 1, 20, 1, "", 7),
        L_TIME = Setting.slider("lyrics.time", "Czas animacji", 0.1f, 1.2f, 0.05f, " s", 0.4f),
        L_POP = Setting.slider("lyrics.pop", "Podskok słowa", 0, 3, 0.1f, "", 1),
        L_OLD = Setting.slider("lyrics.old", "Widoczność poprzednich", 0.1f, 1, 0.05f, "", 0.5f),
        L_FOLLOW = Setting.choice("lyrics.follow", "Położenie", 0, "Podąża za Tobą", "Zostaje w miejscu"),
        L_DISTANCE = Setting.slider("lyrics.distance", "Odległość", 1.5f, 12, 0.5f, " m", 4),
        L_SIZE = Setting.slider("lyrics.size", "Wielkość", 0.4f, 3, 0.1f, "x", 1.3f),
        L_HEIGHT = Setting.slider("lyrics.height", "Wysokość", -3, 3, 0.1f, " m", 0.6f),
        L_GLOW = Setting.slider("lyrics.glow", "Poświata", 0, 1, 0.1f, "", 0.5f),
        L_OUTLINE = Setting.toggle("lyrics.outline", "Obrys", true),
        L_COMETS = Setting.slider("lyrics.comets", "Komety", 0, 6, 1, "", 2),
        L_HISTORY = Setting.slider("lyrics.history", "Poprzednie wersy", 0, 3, 1, "", 1),
        L_IN = Setting.choice("lyrics.in", "Wejście", 1, "Pojawia się", "Wjeżdża z dołu", "Rośnie", "Nadlatuje"),
        L_OUT = Setting.choice("lyrics.out", "Wyjście", 1, "Znika", "Odjeżdża w górę", "Maleje", "Odlatuje"),
        L_OFFSET = Setting.slider("lyrics.offset", "Synchronizacja", -3, 3, 0.05f, " s", 0),
        L_WALLS = Setting.toggle("lyrics.walls", "Widoczny przez bloki", true);

    private static Feature f(String id, String name, String about, String icon, int tab, boolean start, Setting... settings) {
        return new Feature(id, name, about, icon, tab, start, List.of(settings));
    }

    public static final List<Feature> ALL = List.of(
        f("panel", "Styl elementów", "Tło, kolor i zaokrąglenie", Icon.SWATCHES, HUD, true, PANEL, PANEL_ALPHA, PANEL_ROUND, PANEL_TEXT),
        f("fps", "FPS", "Klatki na sekundę", Icon.GAUGE, HUD, true),
        f("ping", "Ping", "Opóźnienie do serwera", Icon.WIFI_HIGH, HUD, true),
        f("coords", "Współrzędne", "Pozycja i kierunek", Icon.MAP_PIN, HUD, true),
        f("keys", "Klawisze i CPS", "WASD i kliknięcia", Icon.KEYBOARD, HUD, true, KEYS_COLOR, KEYS_MOUSE, KEYS_SPACE),
        f("armor", "Zbroja", "Ile jeszcze wytrzyma", Icon.SHIELD, HUD, true),
        f("effects", "Mikstury", "Efekty i ich czas", Icon.FLASK, HUD, true),
        f("compass", "Kompas", "Pasek u góry ekranu", Icon.COMPASS, HUD, false),
        f("graph", "Wykres FPS", "Widać każde ścięcie", Icon.WAVES, HUD, false),
        f("held", "Przedmiot w ręce", "Liczba i wytrzymałość", Icon.HAND_GRABBING, HUD, false),
        f("stock", "Zapasy", "Totemy, jabłka, perły, strzały", Icon.BACKPACK, HUD, false),
        f("clock", "Zegar", "Godzina na komputerze", Icon.CLOCK, HUD, false),
        f("session", "Czas gry", "Od wejścia do świata", Icon.CLOCK_COUNTDOWN, HUD, false),
        f("speed", "Prędkość", "Bloki na sekundę", Icon.PERSON_SIMPLE_RUN, HUD, false),
        f("biome", "Biom", "Gdzie teraz jesteś", Icon.TREE, HUD, false),
        f("day", "Dzień świata", "Ile dni minęło", Icon.CALENDAR, HUD, false),
        f("server", "Adres serwera", "Gdzie grasz", Icon.HARD_DRIVES, HUD, false),
        f("memory", "Pamięć", "Ile zajmuje gra", Icon.MEMORY, HUD, false),

        f("island", "Wyspa", "Godzina, FPS i piosenka u góry", Icon.PILL, HUD, false, ISLAND_SONG, ISLAND_FPS),
        f("tps", "TPS serwera", "20 to pełna prędkość", Icon.CPU, HUD, false),
        f("food", "Nasycenie", "Ile jeszcze bez głodu", Icon.HAMBURGER, HUD, false),
        f("xp", "Doświadczenie", "Poziom i ile brakuje", Icon.STAR, HUD, false),
        f("online", "Gracze na serwerze", "Ilu jest teraz", Icon.USERS, HUD, false),
        f("stoper", "Stoper", "Rusza po włączeniu", Icon.TIMER, HUD, false),
        f("worn", "Zaraz się zepsuje", "Ostrzega o zużytych rzeczach", Icon.WARNING, HUD, true, WORN_AT),

        f("pack", "Paczka zasobów", "Której teraz używasz", Icon.STACK, HUD, false),

        f("song", "Teraz gra", "Okładka, tytuł i czas", Icon.MUSIC_NOTES, MUSIC, true),
        f("lyrics", "Tekst w świecie", "Słowa piosenki w 3D", Icon.QUOTES, MUSIC, true, L_STYLE, L_FONT, L_COLOR, L_ONE, L_TWO, L_ALPHA, L_FOLLOW, L_DISTANCE,
            L_SIZE, L_HEIGHT, L_TURN, L_TILT, L_SMOOTH, L_DEPTH, L_GLOW, L_OUTLINE, L_COMETS, L_HISTORY, L_OLD, L_IN, L_OUT, L_TIME, L_POP, L_OFFSET, L_WALLS),

        f("crosshair", "Własny celownik", "Kształt, kolor i ruch", Icon.CROSSHAIR, FIGHT, false, CROSS_SHAPE, CROSS_COLOR, CROSS_SIZE, CROSS_GAP, CROSS_WIDTH,
            CROSS_DOT, CROSS_EDGE, CROSS_MOVE, CROSS_ENEMY),
        f("mark", "Znacznik trafienia", "Błysk na celowniku", Icon.TARGET, FIGHT, true, MARK_COLOR, MARK_SIZE),
        f("hits", "Cząsteczki trafień", "Wylatują z celu", Icon.SPARKLE, FIGHT, true, HITS_SHAPE, HITS_COLOR, HITS_COUNT, HITS_SIZE, HITS_POWER, HITS_FALL),
        f("wave", "Fala uderzenia", "Rosnący pierścień", Icon.CIRCLES_THREE, FIGHT, true, WAVE_COLOR, WAVE_SIZE),
        f("hurt", "Kolor obrażeń", "Zamiast czerwonego", Icon.DROP, FIGHT, false, HURT_COLOR, HURT_POWER),
        f("sound", "Dźwięk trafienia", "Potwierdza każdy cios", Icon.BELL_RINGING, FIGHT, false, SOUND_KIND, SOUND_LOUD, SOUND_RISE),
        f("kill", "Efekt pokonania", "Gdy cel znika", Icon.SKULL, FIGHT, false, KILL_KIND, KILL_COLOR),
        f("combo", "Combo", "Trafienia pod rząd", Icon.LIGHTNING, FIGHT, false),
        f("reach", "Odległość ciosu", "Z ostatniego trafienia", Icon.RULER, FIGHT, false),
        f("shake", "Mniej trzęsienia", "Kamera przy obrażeniach", Icon.VIBRATE, FIGHT, false, SHAKE),
        f("sprint", "Stały sprint", "Biegniesz bez trzymania", Icon.PERSON_SIMPLE_RUN, FIGHT, false),

        f("boxes", "Hitboxy", "Ramki wokół stworzeń i graczy", Icon.BOUNDING_BOX, FIGHT, false),
        f("tnt", "Czas do wybuchu", "Odliczanie nad TNT", Icon.BOMB, FIGHT, false),
        f("sneak", "Stałe skradanie", "Najlepiej pod klawiszem", Icon.SNEAKER, FIGHT, false),

        f("wings", "Skrzydła", "Machają, gdy biegniesz", Icon.BUTTERFLY, SELF, false, WING_STYLE, WING_COLOR, WING_TIP, WING_SIZE, WING_SPEED),
        f("halo", "Aureola", "Świeci nad głową", Icon.CIRCLE_DASHED, SELF, false, HALO_STYLE, HALO_COLOR, HALO_SIZE, HALO_HEIGHT),
        f("hat", "Szklany kapelusz", "Przezroczysty stożek", Icon.TENT, SELF, false, HAT_COLOR, HAT_SIZE, HAT_TALL, HAT_ALPHA),
        f("orbit", "Krążące iskry", "Latają wokół Ciebie", Icon.PLANET, SELF, false, ORBIT_SHAPE, ORBIT_COLOR, ORBIT_COUNT, ORBIT_SPEED, ORBIT_TAIL),
        f("trail", "Smuga", "Zostaje za Tobą", Icon.WIND, SELF, false, TRAIL_STYLE, TRAIL_COLOR, TRAIL_SIZE, TRAIL_TIME),
        f("feet", "Krąg pod stopami", "Świeci na ziemi", Icon.CIRCLE, SELF, false, FEET_COLOR, FEET_SIZE),
        f("jump", "Fala skoku", "Pierścień przy odbiciu", Icon.SPIRAL, SELF, false, JUMP_COLOR, JUMP_SIZE),
        f("cape", "Peleryna Vanty", "Cztery wzory", Icon.COAT_HANGER, SELF, true, CAPE),
        f("nick", "Twój nick", "Widoczny w trzeciej osobie", Icon.IDENTIFICATION_BADGE, SELF, false),
        f("arm", "Przedmiot w dłoni", "Położenie i wielkość", Icon.HAND, SELF, false, ARM_X, ARM_Y, ARM_Z, ARM_SIZE, ARM_TURN),
        f("swing", "Machanie ręką", "Szybkość i styl ruchu", Icon.HAND_GRABBING, SELF, false, SWING_STYLE, SWING),
        f("pet", "Szklany towarzysz", "Lata obok Ciebie", Icon.MARTINI, SELF, false, PET_SIZE, PET_SIDE),

        f("zoom", "Zoom", "Kółko zmienia zbliżenie", Icon.MAGNIFYING_GLASS, WORLD, true, ZOOM),
        f("points", "Punkty na mapie", "Domy, kopalnie i miejsce śmierci", Icon.PUSH_PIN, WORLD, true, POINT_BEAM, POINT_SIZE),
        f("back", "Kamera z tyłu", "Odległość po naciśnięciu F5", Icon.VIDEO_CAMERA, WORLD, false, BACK),
        f("wide", "Rozciągnięty obraz", "Postacie szersze albo węższe", Icon.RESIZE, WORLD, false, WIDE),
        f("lying", "Przedmioty na płasko", "Leżą zamiast się kręcić", Icon.SHAPES, WORLD, false),
        f("chunks", "Granice chunków", "Siatka świata co 16 bloków", Icon.GRID_NINE, WORLD, false),
        f("bright", "Pełna jasność", "Widać w każdej jaskini", Icon.LIGHTBULB, WORLD, false),
        f("time", "Pora dnia", "Wybierasz godzinę", Icon.MOON_STARS, WORLD, false, TIME, TIME_RUN),
        f("weather", "Pogoda", "Słońce, śnieg albo burza", Icon.CLOUD_SNOW, WORLD, false, WEATHER),
        f("sky", "Kolor nieba", "Niebo i horyzont", Icon.SUN_HORIZON, WORLD, false, SKY_COLOR, FOG_COLOR, SKY_POWER),
        f("air", "Klimat w powietrzu", "Świetliki, płatki, śnieg", Icon.FLOWER_LOTUS, WORLD, false, AIR_KIND, AIR_COLOR, AIR_COUNT, AIR_SIZE, AIR_WIND),
        f("outline", "Obrys bloku", "Blok, na który patrzysz", Icon.CUBE, WORLD, true, LINE_COLOR, LINE_WIDTH, LINE_FILL, LINE_SMOOTH),
        f("break", "Rozbicie bloku", "Wybuch cząsteczek", Icon.CONFETTI, WORLD, false, BREAK_SHAPE, BREAK_COLOR, BREAK_COUNT),
        f("fire", "Niski ogień", "Nie zasłania widoku", Icon.FIRE, WORLD, false, FIRE),
        f("blur", "Rozmycie ruchu", "Płynniejszy obrót kamery", Icon.FILM_STRIP, WORLD, false, BLUR),
        f("vignette", "Winieta", "Ciemniejsze krawędzie", Icon.APERTURE, WORLD, false, VIGNETTE_COLOR, VIGNETTE_POWER),
        f("low", "Mało życia", "Czerwone krawędzie", Icon.HEARTBEAT, WORLD, true, LOW_HP),

        f("title", "Menu główne", "Szklanka zamiast Minecrafta", Icon.BROWSER, SKIN, true),
        f("loading", "Ekran ładowania", "Szklanka, która się napełnia", Icon.HOURGLASS_HIGH, SKIN, true),
        f("backdrop", "Tło menu", "Światło zamiast panoramy", Icon.SPARKLE, SKIN, true),
        f("buttons", "Przyciski i suwaki", "Szklane w każdym menu", Icon.CURSOR_CLICK, SKIN, true),
        f("hotbar", "Pasek przedmiotów", "Szkło i płynny wybór", Icon.RECTANGLE, SKIN, true, BAR_COLOR, BAR_SMOOTH),
        f("dark", "Ciemny ekwipunek", "Skrzynie i plecak bez szarości", Icon.BACKPACK, SKIN, true),
        f("tooltip", "Opisy przedmiotów", "Szklane dymki", Icon.CHAT_TEXT, SKIN, true),
        f("shulker", "Podgląd shulkera", "Zawartość bez otwierania", Icon.PACKAGE, SKIN, true),
        f("titles", "Mniejsze napisy", "Te wielkie na środku ekranu", Icon.TEXT_AA, SKIN, false, TITLE_SIZE),
        f("boss", "Ukryj pasek bossa", "Ten u góry ekranu", Icon.CROWN, SKIN, false),
        f("board", "Ukryj tabelę wyników", "Ta z prawej strony", Icon.LIST_NUMBERS, SKIN, false),
        f("tint", "Własny smak", "Działa ze smakiem „Własny”", Icon.PAINT_BUCKET, SKIN, true, HUE, HUE_SAT),

        f("lore", "Opis broni gracza", "Statystyka z przedmiotu", Icon.SCROLL, PLAYERS, true, LORE_WORD, LORE_FULL, LORE_RANGE),
        f("hide", "Ukryj graczy", "NPC zostają widoczne", Icon.EYE_SLASH, PLAYERS, false, NPC_WORDS),
        f("stream", "Tryb streamera", "Chowa współrzędne, serwer i nick", Icon.MASK_HAPPY, PLAYERS, false),
        f("stamp", "Godzina na czacie", "Przy każdej wiadomości", Icon.CLOCK_COUNTER_CLOCKWISE, PLAYERS, false),

        f("unlock", "Bez blokady FPS", "Wyłącza VSync i limit klatek", Icon.LOCK_OPEN, SPEED, false),
        f("auto", "Pilnowanie FPS", "Mniej efektów, gdy gra zwalnia", Icon.GAUGE, SPEED, true, AUTO_FPS),
        f("far", "Dalekie stworzenia", "Rysuje tylko te w pobliżu", Icon.COW, SPEED, false, FAR_MOBS, FAR_ITEMS, FAR_DECOR),
        f("blocks", "Dalekie skrzynie", "Też tabliczki, głowy i banery", Icon.TREASURE_CHEST, SPEED, false, FAR_BLOCKS),
        f("dust", "Mniej cząsteczek", "Dym, kryty i wybuchy", Icon.CLOUD_FOG, SPEED, false, DUST),
        f("still", "Bez animacji tekstur", "Woda, lawa i ogień stoją", Icon.IMAGES, SPEED, false));

    /** Oznaczone jako nowe w menu. */
    public static final java.util.Set<String> FRESH = java.util.Set.of("island", "tps", "food", "xp", "online", "stoper", "worn", "sneak", "shulker", "titles", "boss", "lyrics", "pack", "boxes", "tnt", "chunks");

    private static final java.util.Map<String, Feature> BY_ID = new java.util.HashMap<>();

    static {
        ALL.forEach(f -> BY_ID.put(f.id, f));
    }

    public static Feature of(String id) {
        Feature f = BY_ID.get(id);
        if (f == null) {
            throw new IllegalArgumentException("Nie ma funkcji " + id);
        }
        return f;
    }

    /** Podpis z aktualnym klawiszem tam, gdzie funkcja go ma. */
    public String hint() {
        return switch (id) {
            case "zoom" -> "Trzymaj " + Vanta.keyName(Vanta.zoomKey) + ", kółko zmienia";
            case "hide" -> about + " (" + Vanta.keyName(Vanta.hideKey) + ")";
            default -> about;
        };
    }
}
