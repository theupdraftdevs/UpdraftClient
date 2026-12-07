package fixtures.loader;

import net.fabricmc.api.ClientModInitializer;

public class ClientMod implements ClientModInitializer {
    @Override
    public void onClientInitialize() {
        OrderLog.record("client");
        System.out.println("client initialized");
    }
}
