package fixtures.loader;

import net.fabricmc.api.ModInitializer;

public class BetaMod implements ModInitializer {
    @Override
    public void onInitialize() {
        if (AlphaMod.count != 1) {
            throw new IllegalStateException("alpha did not run first");
        }
        OrderLog.record("beta");
        System.out.println("beta initialized");
    }
}
