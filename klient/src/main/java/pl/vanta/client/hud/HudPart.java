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

    /** Domyślne odsunięcie od góry w pikselach interfejsu. */
    protected int stack() {
        return 0;
    }

    public abstract int width();

    public abstract int height();

    /** `preview` oznacza edytor: element pokazuje przykład, gdy nie ma czego pokazać. */
    public abstract void draw(GuiGraphics g, boolean preview);

    public boolean visible(boolean preview) {
        return true;
    }

    public Config.Place place() {
        Config.Place p = Vanta.config.places.get(id);
        if (p != null) {
            return p;
        }
        float room = net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScaledHeight() - 2f * Hud.MARGIN - height();
        return new Config.Place(defaultX, stack() > 0 && room > 0 ? Math.min(1, stack() / room) : defaultY);
    }

    /** Miejsce do zmiany w edytorze, zapisywane w ustawieniach. */
    public Config.Place edit() {
        return Vanta.config.places.computeIfAbsent(id, k -> place());
    }
}
