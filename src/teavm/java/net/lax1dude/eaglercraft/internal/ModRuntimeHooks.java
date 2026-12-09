package net.lax1dude.eaglercraft.internal;

import org.teavm.jso.JSBody;

import net.minecraft.client.Minecraft;

/**
 * Small JavaScript-target hook bridge for the browser mod runtime.
 *
 * The browser runtime ships ZIP/class parsers, a validated bytecode decoder,
 * a constrained JVM interpreter, a Fabric compatibility layer and a host
 * binding layer. This bridge exposes the client snapshot, lifecycle events,
 * HUD/frame hooks, Mixin injector dispatch and the mod menu. Other runtimes
 * provide no-op implementations so shared game sources still compile.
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
            updateClientSnapshot0("", 0.0F, 0.0D, 0.0D, 0.0D, 0.0F, false, 0, 0.0F, 0, "", 0, false, false, false, false, false, false, false, false, "[]", "{}");
            return;
        }
        updateClientSnapshot0(client.player.getName().getString(),
                client.player.getHealth(), client.player.posX, client.player.posY,
                client.player.posZ, client.player.rotationYaw, client.player.onGround,
                client.player.getFoodStats().getFoodLevel(),
                client.player.getFoodStats().getSaturationLevel(), client.player.inventory.currentItem,
                client.player.getHeldItemMainhand().getDisplayName().getString(),
                client.player.getHeldItemMainhand().getCount(), client.player.isSprinting(),
                client.player.isSneaking(), client.player.abilities.disableDamage,
                client.player.abilities.isFlying, client.player.abilities.allowFlying,
                client.player.abilities.isCreativeMode, client.player.abilities.allowEdit,
                client.world != null, serializeInventory(client.player.inventory), serializeClientOptions(client));
    }

    private static String serializeInventory(net.minecraft.entity.player.PlayerInventory inventory) {
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < inventory.getSizeInventory(); i++) {
            if (i > 0) json.append(',');
            net.minecraft.item.ItemStack stack = inventory.getStackInSlot(i);
            boolean empty = stack == null || stack.isEmpty();
            json.append("{\"empty\":").append(empty);
            json.append(",\"count\":").append(empty ? 0 : stack.getCount());
            json.append(",\"name\":\"");
            if (!empty) json.append(escapeJson(stack.getDisplayName().getString()));
            json.append("\"");
            json.append(",\"damage\":").append(empty ? 0 : stack.getDamage());
            json.append(",\"maxDamage\":").append(empty ? 0 : stack.getMaxDamage());
            json.append(",\"damageable\":").append(!empty && stack.isDamageable());
            json.append(",\"damaged\":").append(!empty && stack.isDamaged());
            json.append("}");
        }
        return json.append(']').toString();
    }

    private static String escapeJson(String value) {
        StringBuilder escaped = new StringBuilder(value.length() + 16);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\': escaped.append("\\\\"); break;
                case '"': escaped.append("\\\""); break;
                case '\n': escaped.append("\\n"); break;
                case '\r': escaped.append("\\r"); break;
                case '\t': escaped.append("\\t"); break;
                default:
                    if (c < 32) {
                        String hex = Integer.toHexString(c);
                        escaped.append("\\u");
                        for (int pad = hex.length(); pad < 4; pad++) escaped.append('0');
                        escaped.append(hex);
                    } else {
                        escaped.append(c);
                    }
            }
        }
        return escaped.toString();
    }

    private static String serializeClientOptions(Minecraft client) {
        StringBuilder json = new StringBuilder("{");
        net.minecraft.client.GameSettings settings = client.gameSettings;
        if (settings != null) {
            json.append("\"fov\":").append(settings.fov);
            json.append(",\"gamma\":").append(settings.gamma);
            json.append(",\"renderDistanceChunks\":").append(settings.renderDistanceChunks);
            json.append(",\"framerateLimit\":").append(settings.framerateLimit);
            json.append(",\"guiScale\":").append(settings.guiScale);
            json.append(",\"thirdPersonView\":").append(settings.thirdPersonView);
            json.append(",\"hideGUI\":").append(settings.hideGUI);
            json.append(",\"showDebugInfo\":").append(settings.showDebugInfo);
            json.append(",\"vsync\":").append(settings.vsync);
            json.append(",\"fullscreen\":").append(settings.fullscreen);
            json.append(",\"viewBobbing\":").append(settings.viewBobbing);
            json.append(",\"fancyGraphics\":").append(settings.fancyGraphics);
            json.append(",\"pauseOnLostFocus\":").append(settings.pauseOnLostFocus);
            json.append(",\"autoJump\":").append(settings.autoJump);
            json.append(",\"smoothCamera\":").append(settings.smoothCamera);
            json.append(",\"toggleSprintActive\":").append(settings.toggleSprintActive);
            json.append(",\"toggleSneakActive\":").append(settings.toggleSneakActive);
        }
        json.append(",\"controller\":{");
        net.minecraft.client.multiplayer.PlayerController controller = client.playerController;
        if (controller != null) {
            json.append("\"available\":true");
            json.append(",\"creative\":").append(controller.isInCreativeMode());
            json.append(",\"spectator\":").append(controller.isSpectatorMode());
            json.append(",\"notCreative\":").append(controller.isNotCreative());
            json.append(",\"survivalOrAdventure\":").append(controller.gameIsSurvivalOrAdventure());
            json.append(",\"shouldDrawHUD\":").append(controller.shouldDrawHUD());
            json.append(",\"extendedReach\":").append(controller.extendedReach());
            json.append(",\"hittingBlock\":").append(controller.getIsHittingBlock());
            json.append(",\"blockReachDistance\":").append(controller.getBlockReachDistance());
        } else {
            json.append("\"available\":false");
        }
        json.append("}}");
        return json.toString();
    }

    @JSBody(params = { "playerName", "health", "x", "y", "z", "yaw", "onGround", "foodLevel", "saturation", "selectedSlot", "heldItemName", "heldItemCount",
            "sprinting", "sneaking", "disableDamage", "isFlying", "allowFlying",
            "isCreativeMode", "allowEdit", "inWorld", "inventoryJson", "optionsJson" }, script =
            "var root = (typeof window !== 'undefined') ? window : self;" +
            "var runtime = root.updraftModRuntime;" +
            "if (runtime && typeof runtime.setClientSnapshot === 'function') {" +
            "  runtime.setClientSnapshot({ playerName: playerName, health: health, x: x, y: y, z: z, yaw: yaw, onGround: onGround, foodLevel: foodLevel, saturation: saturation, selectedSlot: selectedSlot, heldItemName: heldItemName, heldItemCount: heldItemCount, sprinting: sprinting, sneaking: sneaking, abilities: { disableDamage: disableDamage, isFlying: isFlying, allowFlying: allowFlying, isCreativeMode: isCreativeMode, allowEdit: allowEdit }, inWorld: inWorld, inventory: JSON.parse(inventoryJson), options: JSON.parse(optionsJson) });" +
            "}"
    )
    private static native void updateClientSnapshot0(String playerName, float health, double x, double y, double z, float yaw, boolean onGround, int foodLevel, float saturation, int selectedSlot,
            String heldItemName, int heldItemCount, boolean sprinting, boolean sneaking,
            boolean disableDamage, boolean isFlying, boolean allowFlying,
            boolean isCreativeMode, boolean allowEdit, boolean inWorld, String inventoryJson, String optionsJson);


    /**
     * Runs installed Fabric Mixin injectors at the explicitly bridged HUD hook.
     * The target and arguments are snapshots; this is not general bytecode
     * transformation or arbitrary target-object access.
     */
    public static boolean dispatchMixinInjections(String targetClass, String targetMethod, String targetDescriptor, String point, float partialTicks) {
        ensureRuntime0();
        return dispatchMixinInjections0(targetClass, targetMethod, targetDescriptor, point, partialTicks);
    }

    @JSBody(params = { "targetClass", "targetMethod", "targetDescriptor", "point", "partialTicks" }, script =
            "var root = (typeof window !== 'undefined') ? window : self;" +
            "var runtime = root.updraftModRuntime;" +
            "if (runtime && typeof runtime.dispatchMixinInjections === 'function') {" +
            "  return runtime.dispatchMixinInjections(targetClass, targetMethod, targetDescriptor, point, [partialTicks]);" +
            "}" +
            "return true;"
    )
    private static native boolean dispatchMixinInjections0(String targetClass, String targetMethod, String targetDescriptor, String point, float partialTicks);

    /**
     * Dispatches the Fabric API HudRenderCallback event. The callback receives
     * a no-op MatrixStack snapshot, never a live game object.
     */
    public static void dispatchHudRender(float partialTicks) {
        ensureRuntime0();
        dispatchHudRender0(partialTicks);
    }

    @JSBody(params = { "partialTicks" }, script =
            "var root = (typeof window !== 'undefined') ? window : self;" +
            "var runtime = root.updraftModRuntime;" +
            "if (runtime && typeof runtime.dispatchHudRender === 'function') {" +
            "  runtime.dispatchHudRender(partialTicks);" +
            "}"
    )
    private static native void dispatchHudRender0(float partialTicks);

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
            "var allowed = root.updraftModRuntime.dispatch('living_entity.jump', context);" +
            "if (!allowed) return false;" +
            "if (typeof root.updraftModRuntime.dispatchLivingEntityJump === 'function') {" +
            "  return root.updraftModRuntime.dispatchLivingEntityJump(context);" +
            "}" +
            "return true;"
    )
    private static native boolean dispatchLivingEntityJump0(int entityId, double x, double y, double z, float yaw, boolean sprinting);
}
