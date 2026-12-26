package pl.vanta.client.music;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import pl.vanta.client.Vanta;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Tekst piosenki z czasami z otwartej bazy LRCLIB. */
public final class Lyrics {
    public record Word(String text, long start, long end) {}

    public record Line(String text, long start, long end, List<Word> words) {}

    public enum State { NONE, LOADING, READY, MISSING }

    private static final Pattern TIME = Pattern.compile("\\[(\\d+):(\\d+(?:\\.\\d+)?)]");
    private static final Pattern WORD_TIME = Pattern.compile("<(\\d+):(\\d+(?:\\.\\d+)?)>");
    private static final Pattern NOISE = Pattern.compile(
        "\\s*[(\\[][^)\\]]*(official|video|audio|lyric|visuali[sz]er|remaster|teledysk|clip|hd|4k)[^)\\]]*[)\\]]", Pattern.CASE_INSENSITIVE);
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
        .followRedirects(HttpClient.Redirect.NORMAL).build();

    public static volatile List<Line> lines = List.of();
    public static volatile State state = State.NONE;
    private static volatile String current = "";

    private Lyrics() {}

    static void follow(Music.Track t) {
        String key = t == null ? "" : t.title + "\n" + t.artist;
        if (key.equals(current)) {
            return;
        }
        current = key;
        lines = List.of();
        if (t == null) {
            state = State.NONE;
            return;
        }
        state = State.LOADING;
        long duration = t.duration;
        String title = t.title, artist = t.artist;
        CompletableFuture.supplyAsync(() -> find(title, artist, duration)).whenComplete((found, error) -> {
            if (!key.equals(current)) {
                return; // W międzyczasie zmieniła się piosenka.
            }
            if (error != null) {
                Vanta.LOG.warn("Nie udało się pobrać tekstu: {}", error.toString());
            }
            boolean ok = found != null && !found.isEmpty();
            lines = ok ? found : List.of();
            state = ok ? State.READY : State.MISSING;
        });
    }

    /** Przeglądarki podają „Wykonawca - Tytuł (Official Video)”, a baza potrzebuje czystych nazw. */
    static String[] clean(String title, String artist) {
        title = NOISE.matcher(title).replaceAll("").strip();
        artist = artist.replaceAll("(?i)\\s*-\\s*topic$|vevo$", "").strip();
        int dash = title.indexOf(" - ");
        if (dash > 0) {
            String left = title.substring(0, dash).strip(), right = title.substring(dash + 3).strip();
            boolean version = right.matches("(?i).*(remaster|version|edit|live|mix).*");
            if (version) {
                title = left;
            } else if (!right.isEmpty()) {
                artist = left;
                title = right;
            }
        }
        return new String[] {title, artist};
    }

    private static List<Line> find(String rawTitle, String rawArtist, long duration) {
        String[] c = clean(rawTitle, rawArtist);
        String query = "https://lrclib.net/api/search?track_name=" + encode(c[0]) + "&artist_name=" + encode(c[1]);
        List<Line> best = pick(get(query), duration);
        return best.isEmpty() ? pick(get("https://lrclib.net/api/search?q=" + encode(c[1] + " " + c[0])), duration) : best;
    }

    private static List<Line> pick(String json, long duration) {
        JsonArray list = JsonParser.parseString(json).getAsJsonArray();
        List<JsonObject> synced = new ArrayList<>();
        for (JsonElement e : list) {
            JsonObject o = e.getAsJsonObject();
            JsonElement text = o.get("syncedLyrics");
            // Inna długość to zwykle inna wersja utworu, więc czasy by się nie zgadzały.
            if (text != null && !text.isJsonNull() && (duration <= 0 || gap(o, duration) < 6)) {
                synced.add(o);
            }
        }
        return synced.stream().min(Comparator.comparingDouble(o -> gap(o, duration)))
            .map(o -> parse(o.get("syncedLyrics").getAsString(), duration)).orElse(List.of());
    }

    private static double gap(JsonObject o, long duration) {
        JsonElement d = o.get("duration");
        return duration <= 0 || d == null || d.isJsonNull() ? 3 : Math.abs(d.getAsDouble() - duration / 1000.0);
    }

    private static String encode(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static String get(String url) {
        try {
            HttpRequest r = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15))
                .header("User-Agent", "VantaClient (https://github.com/VantaClient-ctr/VantaClient)").build();
            HttpResponse<String> a = HTTP.send(r, HttpResponse.BodyHandlers.ofString());
            if (a.statusCode() != 200) {
                throw new IllegalStateException("LRCLIB odpowiedział " + a.statusCode());
            }
            return a.body();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private static long ms(Matcher m) {
        return Math.round((Integer.parseInt(m.group(1)) * 60 + Double.parseDouble(m.group(2))) * 1000);
    }

    public static List<Line> parse(String lrc, long duration) {
        record Raw(long at, String text) {}
        List<Raw> raw = new ArrayList<>();
        for (String row : lrc.split("\\R")) {
            Matcher m = TIME.matcher(row);
            List<Long> times = new ArrayList<>();
            int end = 0;
            while (m.find() && m.start() == end) {
                times.add(ms(m));
                end = m.end();
            }
            String text = row.substring(end).strip();
            times.forEach(at -> raw.add(new Raw(at, text)));
        }
        raw.sort(Comparator.comparingLong(Raw::at));
        List<Line> out = new ArrayList<>();
        for (int i = 0; i < raw.size(); i++) {
            Raw r = raw.get(i);
            String plain = WORD_TIME.matcher(r.text).replaceAll(" ").replaceAll("\\s+", " ").strip();
            if (plain.isEmpty() || plain.equals("♪")) {
                continue; // Przerwa instrumentalna.
            }
            long next = i + 1 < raw.size() ? raw.get(i + 1).at : duration > r.at ? duration : r.at + 5000;
            long end = Math.min(next, r.at + 9000);
            out.add(new Line(plain, r.at, end, words(r.text, plain, r.at, end)));
        }
        return List.copyOf(out);
    }

    private static List<Word> words(String text, String plain, long start, long end) {
        List<Word> out = new ArrayList<>();
        Matcher m = WORD_TIME.matcher(text);
        if (m.find()) {
            // Rozszerzony LRC podaje dokładny czas każdego słowa.
            List<Long> at = new ArrayList<>();
            List<String> parts = new ArrayList<>();
            int from;
            do {
                at.add(ms(m));
                from = m.end();
                boolean more = m.find();
                parts.add(text.substring(from, more ? m.start() : text.length()).strip());
                if (!more) {
                    break;
                }
            } while (true);
            for (int i = 0; i < parts.size(); i++) {
                if (!parts.get(i).isEmpty()) {
                    out.add(new Word(parts.get(i), at.get(i), i + 1 < at.size() ? at.get(i + 1) : end));
                }
            }
            if (!out.isEmpty()) {
                return List.copyOf(out);
            }
        }
        // Bez czasów słów dzielimy wers według długości, a na koniec zostawiamy oddech.
        String[] split = plain.split(" ");
        double total = 0;
        for (String w : split) {
            total += w.length() + 2;
        }
        double span = Math.min((end - start) * 0.85, total * 130), at = start;
        for (String w : split) {
            double len = span * (w.length() + 2) / total;
            out.add(new Word(w, Math.round(at), Math.round(at + len)));
            at += len;
        }
        return List.copyOf(out);
    }

    /** Indeks wersu, który już się zaczął, albo -1. */
    public static int at(List<Line> list, long time) {
        int lo = 0, hi = list.size() - 1, best = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (list.get(mid).start <= time) {
                best = mid;
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        return best;
    }
}
