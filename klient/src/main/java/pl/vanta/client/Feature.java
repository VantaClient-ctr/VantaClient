package pl.vanta.client;

import java.util.List;

/** Spis wszystkiego, co można włączyć w menu. */
public record Feature(String id, String name, String about, String icon, int tab, boolean start, List<Setting> settings) {
    public static final String[] TABS = {"Ekran", "Muzyka", "Funkcje", "Świat", "Wygląd"};
    public static final String[] TAB_ICONS = {"\uE32E", "\uE340", "\uE432", "\uE28C", "\uE6C8"};
    public static final String[] TAB_ABOUT = {"Co widzisz podczas gry", "Piosenka i jej tekst", "Ułatwienia pod ręką", "Gracze i serwery", "Kolory i efekty"};

    public static final Setting
        CROSS_SIZE = Setting.slider("cross.size", "Długość ramion", 1, 14, 1, "", 5),
        CROSS_GAP = Setting.slider("cross.gap", "Przerwa w środku", 0, 10, 1, "", 3),
        CROSS_WIDTH = Setting.slider("cross.width", "Grubość", 1, 4, 0.5f, "", 1),
        CROSS_DOT = Setting.toggle("cross.dot", "Kropka w środku", false),
        ZOOM = Setting.slider("zoom.factor", "Zbliżenie na start", 2, 10, 0.5f, "x", 4),
        LORE_WORD = Setting.text("lore.word", "Szukane słowo", "dodatkowe obrażenia"),
        LORE_FULL = Setting.toggle("lore.full", "Cały opis przedmiotu", false),
        LORE_RANGE = Setting.slider("lore.range", "Zasięg", 4, 32, 1, " bl.", 16),
        NPC_WORDS = Setting.text("npc.words", "Nazwy NPC", "UPDATE, KOWAL, KLIKNIJ"),
        TRAIL_SIZE = Setting.slider("trail.size", "Wielkość", 0.4f, 2, 0.1f, "", 0.8f),
        HITS_COUNT = Setting.slider("hits.count", "Liczba cząsteczek", 4, 40, 2, "", 14),
        L_STYLE = Setting.choice("lyrics.style", "Styl", 1, "Cały wers", "Słowo po słowie", "Rozsypane"),
        L_FONT = Setting.choice("lyrics.font", "Czcionka", 1, "Onest", "Unbounded", "Caveat", "Playfair", "Oswald", "Minecraft"),
        L_COLOR = Setting.choice("lyrics.color", "Kolory", 0, "Smak Vanty", "Ogień", "Ocean", "Zorza", "Złoto", "Biały"),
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

    public static final List<Feature> ALL = List.of(
        new Feature("fps", "FPS", "Klatki na sekundę", "\uE628", 0, true, List.of()),
        new Feature("ping", "Ping", "Opóźnienie do serwera", "\uE4EA", 0, true, List.of()),
        new Feature("coords", "Współrzędne", "Pozycja i kierunek", "\uE316", 0, true, List.of()),
        new Feature("keys", "Klawisze i CPS", "WASD i kliknięcia", "\uE2D8", 0, true, List.of()),
        new Feature("armor", "Zbroja", "Ile jeszcze wytrzyma", "\uE40A", 0, true, List.of()),
        new Feature("effects", "Mikstury", "Efekty i ich czas", "\uE79E", 0, true, List.of()),
        new Feature("song", "Teraz gra", "Okładka, tytuł i czas", "\uE340", 1, true, List.of()),
        new Feature("lyrics", "Tekst w świecie", "Słowa piosenki w 3D", "\uE48A", 1, true, List.of(L_STYLE, L_FONT, L_COLOR, L_FOLLOW, L_DISTANCE,
            L_SIZE, L_HEIGHT, L_GLOW, L_OUTLINE, L_COMETS, L_HISTORY, L_IN, L_OUT, L_OFFSET, L_WALLS)),
        new Feature("zoom", "Zoom", "Kółkiem zmieniasz zbliżenie", "\uE30C", 2, true, List.of(ZOOM)),
        new Feature("crosshair", "Własny celownik", "Kształt i kolor", "\uE1D6", 2, false, List.of(CROSS_SIZE, CROSS_GAP, CROSS_WIDTH, CROSS_DOT)),
        new Feature("lore", "Opis broni gracza", "Statystyka z przedmiotu", "\uEB7A", 3, true, List.of(LORE_WORD, LORE_FULL, LORE_RANGE)),
        new Feature("hide", "Ukryj graczy", "NPC zostają widoczne", "\uE224", 3, false, List.of(NPC_WORDS)),
        new Feature("hits", "Pył uderzeń", "Cząsteczki przy trafieniu", "\uE5BA", 4, true, List.of(HITS_COUNT)),
        new Feature("trail", "Smuga za graczem", "Widok z tyłu", "\uE5D2", 4, false, List.of(TRAIL_SIZE)),
        new Feature("outline", "Obrys bloku", "Blok, na który patrzysz", "\uE1DA", 4, true, List.of()),
        new Feature("cape", "Peleryna Vanty", "Widzisz ją tylko Ty", "\uE244", 4, true, List.of()),
        new Feature("loading", "Ekran ładowania", "Logo, które się napełnia", "\uE2B2", 4, true, List.of()));

    public static Feature of(String id) {
        return ALL.stream().filter(f -> f.id.equals(id)).findFirst().orElseThrow();
    }

    /** Podpis z aktualnym klawiszem tam, gdzie funkcja go ma. */
    public String hint() {
        return switch (id) {
            case "zoom" -> about + " (" + Vanta.keyName(Vanta.zoomKey) + ")";
            case "hide" -> about + " (" + Vanta.keyName(Vanta.hideKey) + ")";
            default -> about;
        };
    }
}
