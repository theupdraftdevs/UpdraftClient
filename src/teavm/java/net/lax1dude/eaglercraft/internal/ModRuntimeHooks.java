package net.lax1dude.eaglercraft.internal;

import org.teavm.jso.JSBody;

import net.minecraft.client.Minecraft;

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

    private static boolean initialized;

    private ModRuntimeHooks() {
    }

    public static void initialize() {
        if (initialized) {
            return;
        }
        initialized = true;
        ensureRuntime0();
        loadInstalledMods0();
    }

    /**
     * Dispatches Fabric's END_CLIENT_TICK event after the native client tick.
     * The browser loader ignores this until installed mods have initialized.
     */
    public static void clientTickStart() {
        ensureRuntime0();
        publishClientSnapshot();
        dispatchFabricClientTick0("start");
    }

    public static void clientTickEnd() {
        ensureRuntime0();
        publishClientSnapshot();
        dispatchFabricClientTick0("end");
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
    /**
     * Copies only the small set of client values exposed by the host API.
     * Mod code never receives a reference to the live TeaVM game objects.
     */
    private static void publishClientSnapshot() {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) {
            updateClientSnapshot0("", 0.0F, 0.0D, 0.0D, 0.0D, 0.0F, false, 0, 0.0F, 0, "", 0, false, false, false, false, false, false, false);
            return;
        }
        updateClientSnapshot0(client.player.getName().getString(),
                client.player.getHealth(), client.player.posX, client.player.posY,
                client.player.posZ, client.player.rotationYaw, client.player.onGround,
                client.player.getFoodStats().getFoodLevel(),
                client.player.getFoodStats().getSaturationLevel(), client.player.inventory.currentItem,\n                client.player.getHeldItemMainhand().getDisplayName().getString(),\n                client.player.getHeldItemMainhand().getCount(), client.player.isSprinting(),\n                client.player.isSneaking(), client.player.abilities.disableDamage,\n                client.player.abilities.isFlying, client.player.abilities.allowFlying,\n                client.player.abilities.isCreativeMode, client.player.abilities.allowEdit,\n                client.world != null);
    }

    @JSBody(params = { "playerName", "health", "x", "y", "z", "yaw", "onGround", "foodLevel", "saturation", "selectedSlot", "heldItemName", "heldItemCount",\n            "sprinting", "sneaking", "disableDamage", "isFlying", "allowFlying",\n            "isCreativeMode", "allowEdit", "inWorld" }, script =
            "var root = (typeof window !== 'undefined') ? window : self;" +
            "var runtime = root.updraftModRuntime;" +
            "if (runtime && typeof runtime.setClientSnapshot === 'function') {" +
            "  runtime.setClientSnapshot({ playerName: playerName, health: health, x: x, y: y, z: z, yaw: yaw, onGround: onGround, foodLevel: foodLevel, saturation: saturation, selectedSlot: selectedSlot, heldItemName: heldItemName, heldItemCount: heldItemCount, sprinting: sprinting, sneaking: sneaking, abilities: { disableDamage: disableDamage, isFlying: isFlying, allowFlying: allowFlying, isCreativeMode: isCreativeMode, allowEdit: allowEdit }, inWorld: inWorld });" +
            "}"
    )
    private static native void updateClientSnapshot0(String playerName, float health, double x, double y, double z, float yaw, boolean onGround, int foodLevel, float saturation, int selectedSlot,\n            String heldItemName, int heldItemCount, boolean sprinting, boolean sneaking,\n            boolean disableDamage, boolean isFlying, boolean allowFlying,\n            boolean isCreativeMode, boolean allowEdit, boolean inWorld);


    public static void openModMenu() {
        ensureRuntime0();
        openModMenu0();
    }

    @JSBody(params = {}, script =
            "var root = (typeof window !== 'undefined') ? window : self;" +
            "var runtime = root.updraftModRuntime;" +
            "if (runtime && typeof runtime.loadInstalledMods === 'function' && !runtime.__updraftInstalledModsPromise) {" +
            "  runtime.__updraftInstalledModsPromise = runtime.loadInstalledMods({ environment: 'client', minecraftVersion: '1.14.4' }).catch(function(error) {" +
            "    if (typeof console !== 'undefined' && console.error) console.error('[Updraft Fabric Loader] Startup failed:', error);" +
            "    return null;" +
            "  });" +
            "}"
    )
    private static native void loadInstalledMods0();

    @JSBody(params = { "phase" }, script =
            "var root = (typeof window !== 'undefined') ? window : self;" +
            "var runtime = root.updraftModRuntime;" +
            "if (runtime && typeof runtime.dispatchFabricClientTick === 'function') {" +
            "  return runtime.dispatchFabricClientTick(phase);" +
            "}" +
            "return 0;"
    )
    private static native int dispatchFabricClientTick0(String phase);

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
