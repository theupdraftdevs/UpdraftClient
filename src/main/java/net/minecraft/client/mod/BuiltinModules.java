package net.minecraft.client.mod;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import net.minecraft.client.GameSettings;

/**
 * Registers the client features that live directly in {@link GameSettings}.
 *
 * <p>These used to be reachable only from the old module list. Registering them
 * here puts every feature in the same browser as the build-time mods, with the
 * same enable switch, and keeps the switch backed by the field the renderer
 * actually reads.
 */
public final class BuiltinModules {

    private static boolean initialized;

    private BuiltinModules() {
    }

    public static void init(GameSettings settings) {
        if (initialized) {
            return;
        }
        initialized = true;

        register("updraft.fullbright", "Fullbright", ClientModRegistry.CATEGORY_VISUAL,
                "Lights the world to full block-light so caves and night are readable",
                () -> settings.modFullbright, value -> settings.modFullbright = value);
        register("updraft.no-damage-tint", "No Damage Tint", ClientModRegistry.CATEGORY_VISUAL,
                "Removes the red flash overlay when the player takes damage",
                () -> settings.modNoDamageTint, value -> settings.modNoDamageTint = value);
        register("updraft.no-hurt-cam", "No Hurt Cam", ClientModRegistry.CATEGORY_VISUAL,
                "Stops the camera tilt when the player takes damage",
                () -> settings.modNoHurtCam, value -> settings.modNoHurtCam = value);
        register("updraft.no-bobbing", "No View Bobbing", ClientModRegistry.CATEGORY_VISUAL,
                "Removes the walking camera bob without changing the vanilla option",
                () -> settings.modNoBobbing, value -> settings.modNoBobbing = value);
        register("updraft.no-death-animation", "No Death Animation", ClientModRegistry.CATEGORY_VISUAL,
                "Keeps the normal model pose instead of tipping entities over on death",
                () -> settings.modNoDeathAnimation, value -> settings.modNoDeathAnimation = value);
        register("updraft.custom-crosshair", "Custom Crosshair", ClientModRegistry.CATEGORY_VISUAL,
                "High-contrast outlined crosshair that stays visible on any background",
                () -> settings.modCustomCrosshair, value -> settings.modCustomCrosshair = value);
        register("updraft.low-fire", "Low Fire", ClientModRegistry.CATEGORY_VISUAL,
                "Moves the first-person fire overlay down so it blocks less of the view",
                () -> settings.modLowFire, value -> settings.modLowFire = value);
        register("updraft.low-shield", "Low Shield", ClientModRegistry.CATEGORY_VISUAL,
                "Lowers the first-person shield so it covers less of the screen",
                () -> settings.modLowShield, value -> settings.modLowShield = value);

        register("updraft.modern-hud", "Modern HUD", ClientModRegistry.CATEGORY_HUD,
                "Replaces the plain FPS and coordinate text with the Updraft info panel",
                () -> settings.modModernHud, value -> settings.modModernHud = value);
        register("updraft.classic-armor-hud", "Classic Armor HUD", ClientModRegistry.CATEGORY_HUD,
                "Compact armor durability readout drawn by the client itself",
                () -> settings.modArmorHud, value -> settings.modArmorHud = value);
        register("updraft.classic-totem-counter", "Classic Totem Counter", ClientModRegistry.CATEGORY_HUD,
                "Counts Totems of Undying in the main and off-hand inventories",
                () -> settings.modTotemCounter, value -> settings.modTotemCounter = value);
        register("updraft.shield-status", "Shield Status", ClientModRegistry.CATEGORY_HUD,
                "Shows your shield durability and whether it is blocking",
                () -> settings.modShieldStatus, value -> settings.modShieldStatus = value);

        register("updraft.combat-hitboxes", "Combat Hitboxes", ClientModRegistry.CATEGORY_COMBAT,
                "Draws the hitbox of the entity under your crosshair",
                () -> settings.modCombatHitboxes, value -> settings.modCombatHitboxes = value);
        register("updraft.toggle-sprint", "Toggle Sprint", ClientModRegistry.CATEGORY_COMBAT,
                "Tap the sprint key to latch sprinting instead of holding it",
                () -> settings.modToggleSprint, value -> {
                    settings.modToggleSprint = value;
                    if (!value) {
                        settings.toggleSprintActive = false;
                    }
                });
        register("updraft.toggle-sneak", "Toggle Sneak", ClientModRegistry.CATEGORY_UTILITY,
                "Tap the sneak key to stay crouched until you tap it again",
                () -> settings.modToggleSneak, value -> {
                    settings.modToggleSneak = value;
                    if (!value) {
                        settings.toggleSneakActive = false;
                    }
                });

        register("updraft.freelook", "Freelook", ClientModRegistry.CATEGORY_WORLD,
                "Hold the Freelook key to look around without turning your player",
                () -> settings.modFreelook, value -> settings.modFreelook = value);
        register("updraft.waypoints", "Waypoints", ClientModRegistry.CATEGORY_WORLD,
                "Press the waypoint key to save a location, then see its distance in the HUD",
                () -> settings.modWaypoints, value -> settings.modWaypoints = value);
        register("updraft.zoom", "Zoom", ClientModRegistry.CATEGORY_WORLD,
                "Hold the Zoom key for a smooth, adjustable spyglass-style zoom",
                () -> settings.modZoom, value -> settings.modZoom = value);

        register("jei", "JEI Item Browser", ClientModRegistry.CATEGORY_UTILITY,
                "Search every item in the registry and give it to yourself in creative",
                () -> settings.modJei, value -> settings.modJei = value);
        register("worldshare", "World Sharing", ClientModRegistry.CATEGORY_WORLD,
                "Export a world as a portable .epk file from the pause menu or a keybind",
                () -> settings.modWorldShare, value -> settings.modWorldShare = value);

        register("updraft.particle-culling", "Particle Culling", ClientModRegistry.CATEGORY_PERFORMANCE,
                "Skips particles outside the camera frustum to reduce draw calls",
                () -> settings.modParticleCulling, value -> settings.modParticleCulling = value);
        register("updraft.no-entity-glow", "No Entity Glow", ClientModRegistry.CATEGORY_PERFORMANCE,
                "Disables the full-screen entity outline pass for glowing entities",
                () -> settings.modNoEntityGlow, value -> settings.modNoEntityGlow = value);

        register("updraft.chat-timestamps", "Chat Timestamps", ClientModRegistry.CATEGORY_UTILITY,
                "Prefixes every chat line with the local time it arrived",
                () -> settings.modChatTimestamps, value -> settings.modChatTimestamps = value);

        BuiltinHud.init();
        BuiltinChat.init();
    }

    private static void register(String id, String name, String category, String description,
                                 BooleanSupplier getter, Consumer<Boolean> setter) {
        ClientModRegistry.registerBuiltin(id, name, description, category, getter, setter);
    }

}
