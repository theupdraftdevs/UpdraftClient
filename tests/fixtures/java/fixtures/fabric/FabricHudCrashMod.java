package fixtures.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

/** Registers a HUD callback that always fails, to exercise crash isolation. */
public final class FabricHudCrashMod implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        HudRenderCallback.EVENT.register((matrixStack, tickDelta) -> {
            throw new IllegalStateException("hud callback failed");
        });
    }
}
