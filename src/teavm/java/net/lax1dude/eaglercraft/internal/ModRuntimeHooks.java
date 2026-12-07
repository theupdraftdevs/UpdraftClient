package net.lax1dude.eaglercraft.internal;

import org.teavm.jso.JSBody;

/**
 * Small JavaScript-target hook bridge for the browser mod runtime.
 *
 * The browser runtime now ships real ZIP/class parsers, a validated bytecode
 * decoder, an optional constrained JVM interpreter and a host-library binding
 * layer. This Java bridge still only exposes event hooks and the mod menu to
 * the game; loading Fabric entrypoints and Mixin bytecode transformation are
 * later milestones. Other runtimes provide no-op implementations so shared
 * game sources still compile.
 */
public final class ModRuntimeHooks {

    private ModRuntimeHooks() {
    }

    public static void initialize() {
        ensureRuntime0();
    }

    /**
     * Dispatches a cancellable event. Returning false from a listener prevents
     * the hooked game operation from running.
     */
    public static boolean allow(String eventName) {
        ensureRuntime0();
        return dispatch0(eventName);
    }

    /**
     * Dispatches the jump event with a read-only snapshot of the entity state.
     * The snapshot avoids exposing TeaVM's internal Java object representation.
     */
    public static boolean allowLivingEntityJump(int entityId, double x, double y, double z, float yaw, boolean sprinting) {
        ensureRuntime0();
        return dispatchLivingEntityJump0(entityId, x, y, z, yaw, sprinting);
    }

    private static void ensureRuntime0() {
        ModRuntimeScript.install();
    }

    public static void openModMenu() {
        ensureRuntime0();
        openModMenu0();
    }

    @JSBody(params = {}, script =
            "var root = (typeof window !== 'undefined') ? window : self;" +
            "root.updraftModRuntime.openModMenu();"
    )
    private static native void openModMenu0();

    @JSBody(params = { "eventName" }, script =
            "var root = (typeof window !== 'undefined') ? window : self;" +
            "return root.updraftModRuntime.dispatch(eventName);"
    )
    private static native boolean dispatch0(String eventName);

    @JSBody(params = { "entityId", "x", "y", "z", "yaw", "sprinting" }, script =
            "var root = (typeof window !== 'undefined') ? window : self;" +
            "var context = Object.freeze({" +
            "  entityId: entityId," +
            "  position: Object.freeze({ x: x, y: y, z: z })," +
            "  yaw: yaw," +
            "  sprinting: sprinting" +
            "});" +
            "return root.updraftModRuntime.dispatch('living_entity.jump', context);"
    )
    private static native boolean dispatchLivingEntityJump0(int entityId, double x, double y, double z, float yaw, boolean sprinting);
}
