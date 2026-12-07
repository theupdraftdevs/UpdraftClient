package fixtures.loader;

import net.fabricmc.api.ClientModInitializer;

public class ClientMod implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        OrderLog.record("client");
        System.out.println("client initialized");
    }
}
