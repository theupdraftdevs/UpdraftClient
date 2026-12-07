package net.minecraft.client.mod;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.IngameGui;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.ITextComponent;

/**
 * Explicit event hooks for Updraft-native feature modules.
 *
 * The client is compiled ahead of time, so these dispatchers are ordinary
 * integration points, not Fabric API events or runtime bytecode weaving.
 * Feature modules register listeners from their initialization entry point.
 *
 * Listeners registered by a disabled feature are skipped, so its behavior can
 * be switched off from the client module settings without rebuilding.
 */
public final class ClientModEvents {

    /** Draws extra HUD lines. Called after the vanilla and built-in HUD overlays. */
    public interface HudListener {
        void renderHud(Minecraft mc, IngameGui gui, float partialTicks, int width, int height);
    }

    /** Called once per client tick, while a world is loaded. */
    public interface TickListener {
        void onClientTick(Minecraft mc);
    }

    /** Returns a multiplier for the vanilla hurt-camera tilt. */
    public interface HurtCameraListener {
        float getHurtCameraScale();
    }

    /** Called after the player attacks an entity, with the reach distance in blocks. */
    public interface AttackListener {
        void onAttack(Minecraft mc, Entity target, double distance);
    }

    /** Called for hotbar scroll. Return {@code true} to swallow the scroll. */
    public interface ScrollListener {
        boolean onMouseScroll(Minecraft mc, double amount);
    }

    /** Called while an item tooltip is being built, before it is drawn. */
    public interface TooltipListener {
        void modifyTooltip(ItemStack stack, List<String> lines, boolean advanced);
    }

    /** Called for every chat line before it is added to the chat history. */
    public interface ChatListener {
        ITextComponent modifyChat(Minecraft mc, ITextComponent message, int chatLineId);
    }

    /** Called when the active screen changes (null when returning to game). */
    public interface ScreenListener {
        void onScreenChanged(Minecraft mc, net.minecraft.client.gui.screen.Screen newScreen);
    }

    private static final List<Registration<HudListener>> HUD = new ArrayList<Registration<HudListener>>();
    private static final List<Registration<TickListener>> TICKS = new ArrayList<Registration<TickListener>>();
    private static final List<Registration<HurtCameraListener>> HURT_CAMERA = new ArrayList<Registration<HurtCameraListener>>();
    private static final List<Registration<AttackListener>> ATTACKS = new ArrayList<Registration<AttackListener>>();
    private static final List<Registration<ScrollListener>> SCROLLS = new ArrayList<Registration<ScrollListener>>();
    private static final List<Registration<TooltipListener>> TOOLTIPS = new ArrayList<Registration<TooltipListener>>();
    private static final List<Registration<ChatListener>> CHATS = new ArrayList<Registration<ChatListener>>();
    private static final List<Registration<ScreenListener>> SCREENS = new ArrayList<Registration<ScreenListener>>();

    /** Mod ids that registered at least one listener (i.e. actually do something). */
    private static final Set<String> FUNCTIONAL = new HashSet<String>();

    private ClientModEvents() {
    }

    /**
     * Marks a mod as functional when its effect is applied from a shared renderer
     * or menu instead of through one of the listener interfaces above.
     */
    public static void markFunctional(String modId) {
        if (modId != null) {
            FUNCTIONAL.add(modId);
        }
    }

    /** Distinct ids of every module that draws HUD lines, in registration order. */
    public static List<String> getHudModIds() {
        Set<String> ids = new java.util.LinkedHashSet<String>();
        for (int i = 0; i < HUD.size(); ++i) {
            String id = HUD.get(i).modId;
            if (id != null) {
                ids.add(id);
            }
        }
        return new ArrayList<String>(ids);
    }

    public static void registerHud(String modId, HudListener listener) {
        HUD.add(new Registration<HudListener>(modId, listener));
        if (modId != null) { FUNCTIONAL.add(modId); }
    }

    public static void registerTick(String modId, TickListener listener) {
        TICKS.add(new Registration<TickListener>(modId, listener));
        if (modId != null) { FUNCTIONAL.add(modId); }
    }

    public static void registerHurtCamera(String modId, HurtCameraListener listener) {
        HURT_CAMERA.add(new Registration<HurtCameraListener>(modId, listener));
        if (modId != null) { FUNCTIONAL.add(modId); }
    }

    public static void registerAttack(String modId, AttackListener listener) {
        ATTACKS.add(new Registration<AttackListener>(modId, listener));
        if (modId != null) { FUNCTIONAL.add(modId); }
    }

    public static void registerScroll(String modId, ScrollListener listener) {
        SCROLLS.add(new Registration<ScrollListener>(modId, listener));
        if (modId != null) { FUNCTIONAL.add(modId); }
    }

    public static void registerTooltip(String modId, TooltipListener listener) {
        TOOLTIPS.add(new Registration<TooltipListener>(modId, listener));
        if (modId != null) { FUNCTIONAL.add(modId); }
    }

    public static void registerChat(String modId, ChatListener listener) {
        CHATS.add(new Registration<ChatListener>(modId, listener));
        if (modId != null) { FUNCTIONAL.add(modId); }
    }

    public static void registerScreen(String modId, ScreenListener listener) {
        SCREENS.add(new Registration<ScreenListener>(modId, listener));
        if (modId != null) { FUNCTIONAL.add(modId); }
    }

    public static void screenChanged(Minecraft mc, net.minecraft.client.gui.screen.Screen newScreen) {
        for (int i = 0; i < SCREENS.size(); ++i) {
            Registration<ScreenListener> r = SCREENS.get(i);
            if (ClientModRegistry.isEnabled(r.modId)) {
                try { r.listener.onScreenChanged(mc, newScreen); } catch (Throwable ignored) { }
            }
        }
    }

    public static void renderHud(Minecraft mc, IngameGui gui, float partialTicks, int width, int height) {
        // Every HUD listener shares one vertical stack, otherwise each mod would
        // start at the same corner and draw over the mod registered before it.
        ModHud.beginFrame(mc);
        for (int i = 0; i < HUD.size(); ++i) {
            Registration<HudListener> registration = HUD.get(i);
            if (ClientModRegistry.isEnabled(registration.modId)) {
                ModHud.setCurrentModule(registration.modId);
                registration.listener.renderHud(mc, gui, partialTicks, width, height);
            }
        }
        ModHud.setCurrentModule(null);
    }

    public static void clientTick(Minecraft mc) {
        for (int i = 0; i < TICKS.size(); ++i) {
            Registration<TickListener> registration = TICKS.get(i);
            if (ClientModRegistry.isEnabled(registration.modId)) {
                registration.listener.onClientTick(mc);
            }
        }
    }

    public static float getHurtCameraScale() {
        float scale = 1.0F;
        for (int i = 0; i < HURT_CAMERA.size(); ++i) {
            Registration<HurtCameraListener> registration = HURT_CAMERA.get(i);
            if (ClientModRegistry.isEnabled(registration.modId)) {
                scale *= registration.listener.getHurtCameraScale();
            }
        }
        return scale;
    }

    public static boolean hasHurtCameraListeners() {
        return !HURT_CAMERA.isEmpty();
    }

    public static void attack(Minecraft mc, Entity target, double distance) {
        for (int i = 0; i < ATTACKS.size(); ++i) {
            Registration<AttackListener> registration = ATTACKS.get(i);
            if (ClientModRegistry.isEnabled(registration.modId)) {
                registration.listener.onAttack(mc, target, distance);
            }
        }
    }

    public static ITextComponent modifyChat(Minecraft mc, ITextComponent message, int chatLineId) {
        ITextComponent result = message;
        for (int i = 0; i < CHATS.size(); ++i) {
            Registration<ChatListener> registration = CHATS.get(i);
            if (ClientModRegistry.isEnabled(registration.modId)) {
                result = registration.listener.modifyChat(mc, result, chatLineId);
            }
        }
        return result;
    }

    public static void modifyTooltip(ItemStack stack, List<String> lines, boolean advanced) {
        for (int i = 0; i < TOOLTIPS.size(); ++i) {
            Registration<TooltipListener> registration = TOOLTIPS.get(i);
            if (ClientModRegistry.isEnabled(registration.modId)) {
                registration.listener.modifyTooltip(stack, lines, advanced);
            }
        }
    }

    /** Returns {@code true} when a mod consumed the scroll. */
    public static boolean mouseScroll(Minecraft mc, double amount) {
        boolean handled = false;
        for (int i = 0; i < SCROLLS.size(); ++i) {
            Registration<ScrollListener> registration = SCROLLS.get(i);
            if (ClientModRegistry.isEnabled(registration.modId)) {
                handled |= registration.listener.onMouseScroll(mc, amount);
            }
        }
        return handled;
    }

    /** Returns true when the given mod registered at least one listener. Built-ins are always functional. */
    public static boolean isFunctional(String modId) {
        if (modId == null) {
            return true;
        }
        if (modId.startsWith("updraft.") || ClientModRegistry.isBuiltin(modId)) {
            return true;
        }
        return FUNCTIONAL.contains(modId);
    }

    private static final class Registration<T> {
        final String modId;
        final T listener;

        Registration(String modId, T listener) {
            this.modId = modId;
            this.listener = listener;
        }
    }

}
