package net.lax1dude.eaglercraft.internal;

/**
 * Compatibility no-op bridge retained for shared game-source call sites.
 *
 * The experimental browser mod loader and its event, Mixin, and menu hooks
 * have been removed from the TeaVM client runtime.
 */
public final class ModRuntimeHooks {

    private ModRuntimeHooks() {
    }

    public static void initialize() {
    }

    public static void clientTickStart() {
    }

    public static void clientTickEnd() {
    }

    public static boolean allow(String eventName) {
        return true;
    }

    public static boolean allowLivingEntityJump(int entityId, double x, double y, double z, float yaw, boolean sprinting) {
        return true;
    }

    public static boolean dispatchMixinInjections(String targetClass, String targetMethod, String targetDescriptor, String point, float partialTicks) {
        return true;
    }

    public static void dispatchHudRender(float partialTicks) {
    }

    public static void openModMenu() {
    }
}
