package fixtures.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Real, javac-compiled Mixin used by the end-to-end loader tests. It targets a
 * bridged HUD hook so the browser runtime must parse the annotations, build the
 * dispatch plan and execute the interpreted injector bodies.
 */
@Mixin(targets = "net.minecraft.client.gui.IngameGui")
public final class HudMixin {
    public static int headCalls = 0;
    public static int returnCalls = 0;
    public static int tailCalls = 0;
    public static float lastPartialTicks = -1.0F;

    @Inject(method = "renderGameOverlay(F)V", at = @At("HEAD"), cancellable = true)
    private static void onRenderHead(float partialTicks, CallbackInfo ci) {
        headCalls++;
        lastPartialTicks = partialTicks;
        if (partialTicks < 0.0F) {
            ci.cancel();
        }
    }

    @Inject(method = "renderGameOverlay(F)V", at = @At("RETURN"))
    private static void onRenderReturn(float partialTicks, CallbackInfo ci) {
        returnCalls++;
    }

    @Inject(method = "renderGameOverlay(F)V", at = @At("TAIL"))
    private static void onRenderTail(float partialTicks, CallbackInfo ci) {
        tailCalls++;
    }
}
