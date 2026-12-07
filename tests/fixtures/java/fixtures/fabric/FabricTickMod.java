package fixtures.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public final class FabricTickMod implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientTickEvents.START_CLIENT_TICK.register(client -> TickCounter.startTicks++);
        ClientTickEvents.END_CLIENT_TICK.register(client -> TickCounter.endTicks++);
    }
}
