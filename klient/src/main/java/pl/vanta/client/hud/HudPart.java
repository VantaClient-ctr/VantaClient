package pl.vanta.client.hud;

import net.minecraft.client.gui.GuiGraphics;
import pl.vanta.client.Config;
import pl.vanta.client.Vanta;

/** Jeden element na ekranie gry. Rysuje się od punktu (0, 0). */
public abstract class HudPart {
    public final String id, name, about;
    private final float defaultX, defaultY;

    protected HudPart(String id, String name, String about, float x, float y) {
        this.id = id;
        this.name = name;
        this.about = about;
        this.defaultX = x;
        this.defaultY = y;
    }

    public abstract int width();

    public abstract int height();

    /** `preview` oznacza edytor: element pokazuje przykład, gdy nie ma czego pokazać. */
    public abstract void draw(GuiGraphics g, boolean preview);

    public boolean visible(boolean preview) {
        return true;
    }

    public Config.Place place() {
        return Vanta.config.places.computeIfAbsent(id, k -> new Config.Place(defaultX, defaultY));
    }
}
