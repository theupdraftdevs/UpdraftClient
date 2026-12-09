package net.fabricmc.fabric.api.client.rendering.v1;

import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.util.math.MatrixStack;

/** Compile-time stand-in for Fabric API's HUD render callback. */
@FunctionalInterface
public interface HudRenderCallback {
    Event<HudRenderCallback> EVENT = null;

    void onHudRender(MatrixStack matrixStack, float tickDelta);
}
