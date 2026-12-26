package net.minecraft.client.main;

/** Udaje grę: wypisuje argumenty i kończy pracę. */
public class Main {
    public static void main(String[] a) throws Exception {
        System.out.println("[main/INFO] Uruchomiono Minecrafta (atrapa)");
        System.out.println("CP=" + System.getProperty("java.class.path"));
        System.out.println("RAM=" + Runtime.getRuntime().maxMemory() / 1048576);
        for (String s : a) System.out.println("ARG=" + s);
        System.out.println("[Render thread/WARN] Przykładowe ostrzeżenie");
        Thread.sleep(Long.parseLong(System.getenv().getOrDefault("MOCK_GAME_MS", "300")));
    }
}
