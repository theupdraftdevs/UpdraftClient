package net.fabricmc.fabric.api.client.event.lifecycle.v1;

import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.Minecraft;

public final class ClientTickEvents {
    public interface EndTick {
        void onEndTick(Minecraft client);
    }

    public static final Event<EndTick> END_CLIENT_TICK = null;

    private ClientTickEvents() {
    }
}
