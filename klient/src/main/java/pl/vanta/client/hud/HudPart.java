package pl.vanta.client.hud;

import net.minecraft.client.gui.GuiGraphics;
import pl.vanta.client.Config;
import pl.vanta.client.Vanta;

/** Jeden element na ekranie gry. Rysuje się od punktu (0, 0). */
public abstract class HudPart {
    public final String id;
    private final float defaultX, defaultY;

    protected HudPart(String id, float x, float y) {
        this.id = id;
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

    /** Elementy, które muszą się ruszać w każdej klatce, nie trafiają do obrazka. */
    protected boolean smooth() {
        return false;
    }

    public Config.Place place() {
        Config.Place p = Vanta.config.places.get(id);
        return p != null ? p : new Config.Place(defaultX, defaultY);
    }

    /** Miejsce do zmiany w edytorze, zapisywane w ustawieniach. */
    public Config.Place edit() {
        return Vanta.config.places.computeIfAbsent(id, k -> place());
    }
}
