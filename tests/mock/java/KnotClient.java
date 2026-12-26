package net.fabricmc.loader.impl.launch.knot;

/** Atrapa startera Fabric: przekazuje sterowanie do gry. */
public class KnotClient {
    public static void main(String[] a) throws Exception {
        System.out.println("[main/INFO] Fabric Loader (atrapa)");
        net.minecraft.client.main.Main.main(a);
    }
}
