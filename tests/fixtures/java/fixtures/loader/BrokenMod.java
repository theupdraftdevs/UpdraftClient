package fixtures.loader;

import net.fabricmc.api.ModInitializer;

public class BrokenMod implements ModInitializer {
    @Override
    public void onInitialize() {
        OrderLog.record("broken");
        throw new IllegalStateException("boom");
    }
}
