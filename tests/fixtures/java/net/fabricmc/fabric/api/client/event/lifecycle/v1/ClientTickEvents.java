package net.fabricmc.fabric.api.client.event.lifecycle.v1;

import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.Minecraft;

public final class ClientTickEvents {
    public interface StartTick {
        void onStartTick(Minecraft client);
    }

    public interface EndTick {
        void onEndTick(Minecraft client);
    }

    public static final Event<StartTick> START_CLIENT_TICK = null;
    public static final Event<EndTick> END_CLIENT_TICK = null;

    private ClientTickEvents() {
    }
}
