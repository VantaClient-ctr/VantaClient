package pl.vanta.client;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import pl.vanta.client.gui.HudEditor;
import pl.vanta.client.gui.LyricsEditor;
import pl.vanta.client.gui.VantaScreen;
import pl.vanta.client.music.Lyrics;
import pl.vanta.client.music.Music;

import java.util.function.Supplier;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

/** Komendy na czacie. Obsługuje je klient, serwer ich nie widzi. */
public final class Commands {
    /** Czat zamyka się po wysłaniu komendy, więc okno otwieramy dopiero w następnym takcie. */
    private static Supplier<Screen> next;

    private Commands() {}

    public static void tick(Minecraft mc) {
        if (next != null && mc.screen == null) {
            Supplier<Screen> n = next;
            next = null;
            mc.setScreen(n.get());
        }
    }

    private static int say(FabricClientCommandSource s, String text) {
        s.sendFeedback(Component.literal(text));
        return 1;
    }

    private static int open(Supplier<Screen> screen) {
        next = screen;
        return 1;
    }

    private static int flip(FabricClientCommandSource s, String id, String name) {
        Vanta.config.toggle(id);
        return say(s, name + (Vanta.config.on(id) ? ": włączone" : ": wyłączone"));
    }

    private static String status() {
        Music.Track t = Music.track();
        if (t == null) {
            return "Nic teraz nie gra.";
        }
        return t.artist + " - " + t.title + (switch (Lyrics.state) {
            case READY -> ". Tekst jest gotowy.";
            case LOADING -> ". Szukam tekstu.";
            case MISSING -> ". Tej piosenki nie ma w bazie tekstów.";
            default -> ".";
        });
    }

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((d, access) -> {
            d.register(literal("vanta").executes(c -> open(() -> new VantaScreen(null))));
            d.register(literal("vtlore")
                .then(literal("toggle").executes(c -> flip(c.getSource(), "lore", "Opis broni gracza")))
                .then(literal("fulllore").executes(c -> {
                    Feature.LORE_FULL.set(Feature.LORE_FULL.on() ? 0 : 1);
                    Vanta.config.save();
                    return say(c.getSource(), Feature.LORE_FULL.on() ? "Pokazuję cały opis przedmiotu" : "Pokazuję tylko szukaną linię");
                }))
                .then(literal("position").executes(c -> open(HudEditor::new)))
                .then(literal("word").then(argument("slowo", StringArgumentType.greedyString()).executes(c -> {
                    String w = StringArgumentType.getString(c, "slowo").strip();
                    Feature.LORE_WORD.setText(w.substring(0, Math.min(80, w.length())));
                    Vanta.config.save();
                    return say(c.getSource(), "Szukam linii ze słowem: " + Feature.LORE_WORD.text());
                }))));
            var looks = literal("preset");
            LyricsEditor.LOOKS.keySet().forEach(n -> looks.then(literal(n.toLowerCase(java.util.Locale.ROOT)).executes(c -> {
                LyricsEditor.look(n);
                return say(c.getSource(), "Wygląd tekstu: " + n);
            })));
            d.register(literal("lyrics")
                .executes(c -> open(() -> new LyricsEditor(null)))
                .then(literal("editor").executes(c -> open(() -> new LyricsEditor(null))))
                .then(literal("toggle").executes(c -> flip(c.getSource(), "lyrics", "Tekst piosenki")))
                .then(literal("status").executes(c -> say(c.getSource(), status())))
                .then(looks)
                .then(literal("offset").then(argument("sekundy", FloatArgumentType.floatArg(-3, 3)).executes(c -> {
                    Feature.L_OFFSET.set(FloatArgumentType.getFloat(c, "sekundy"));
                    Vanta.config.save();
                    return say(c.getSource(), "Przesunięcie tekstu: " + Feature.L_OFFSET.show());
                }))));
        });
    }
}
