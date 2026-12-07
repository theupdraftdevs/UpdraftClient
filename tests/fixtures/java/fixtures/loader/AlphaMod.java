package fixtures.loader;

import net.fabricmc.api.ModInitializer;

public class AlphaMod implements ModInitializer {
    public static int count;

    @Override
    public void onInitialize() {
        count++;
        OrderLog.record("alpha");
        System.out.println("alpha initialized");
    }
}
