package pl.vanta.client;

/** Jedno ustawienie funkcji: suwak, wybór z listy, przełącznik albo tekst. */
public final class Setting {
    public enum Kind { SLIDER, CHOICE, SWITCH, TEXT, COLOR }

    public final Kind kind;
    public final String key, label, unit, defaultText;
    public final float min, max, step, defaultValue;
    public final String[] options;

    private Setting(Kind kind, String key, String label, float min, float max, float step, String unit, float value, String text, String... options) {
        this.kind = kind;
        this.key = key;
        this.label = label;
        this.min = min;
        this.max = max;
        this.step = step;
        this.unit = unit;
        this.defaultValue = value;
        this.defaultText = text;
        this.options = options;
    }

    public static Setting slider(String key, String label, float min, float max, float step, String unit, float value) {
        return new Setting(Kind.SLIDER, key, label, min, max, step, unit, value, "");
    }

    public static Setting choice(String key, String label, int value, String... options) {
        return new Setting(Kind.CHOICE, key, label, 0, options.length - 1, 1, "", value, "", options);
    }

    public static Setting toggle(String key, String label, boolean value) {
        return new Setting(Kind.SWITCH, key, label, 0, 1, 1, "", value ? 1 : 0, "");
    }

    public static Setting text(String key, String label, String value) {
        return new Setting(Kind.TEXT, key, label, 0, 0, 0, "", 0, value);
    }

    /** Gotowe kolory do wyboru. Pierwszy to zawsze smak klienta, ostatni to tęcza. */
    public static final int[] PALETTE = {0, 0xFFFFFFFF, 0xFFFF4D4D, 0xFFFF9E3D, 0xFFFFE066, 0xFF5CF27A, 0xFF4DE8FF, 0xFF4D7BFF, 0xFFB06BFF, 0xFFFF6BD0, 0xFF14161B, 0};

    public static Setting color(String key, String label, int value) {
        return new Setting(Kind.COLOR, key, label, 0, PALETTE.length - 1, 1, "", value, "");
    }

    public static int swatch(int i) {
        return i == 0 ? Vanta.config.tint() : i == PALETTE.length - 1 ? Flavor.rainbow(0) : PALETTE[i];
    }

    public int color() {
        return color(0);
    }

    /** `shift` przesuwa barwę, dzięki czemu tęcza układa się wzdłuż kształtu. */
    public int color(float shift) {
        boolean rainbow = index() == PALETTE.length - 1 || index() == 0 && Vanta.config.flavor == Flavor.RAINBOW;
        return rainbow ? Flavor.rainbow(shift) : swatch(index());
    }

    public float get() {
        Float v = Vanta.config.numbers.get(key);
        return v == null ? defaultValue : Math.clamp(v, min, max);
    }

    public int index() {
        return Math.round(get());
    }

    public boolean on() {
        return get() > 0.5f;
    }

    public void set(float v) {
        Vanta.config.numbers.put(key, Math.clamp(min + Math.round((v - min) / step) * step, min, max));
    }

    public String text() {
        return Vanta.config.texts.getOrDefault(key, defaultText);
    }

    public void setText(String v) {
        Vanta.config.texts.put(key, v);
    }

    public void reset() {
        Vanta.config.numbers.remove(key);
        Vanta.config.texts.remove(key);
    }

    public String show() {
        float v = get();
        String n = step >= 1 ? String.valueOf(Math.round(v)) : String.format(java.util.Locale.ROOT, step >= 0.1f ? "%.1f" : "%.2f", v).replace('.', ',');
        return n + unit;
    }
}
