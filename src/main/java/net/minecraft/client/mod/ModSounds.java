package net.minecraft.client.mod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SimpleSound;
import net.minecraft.util.SoundEvents;

/**
 * UI sound helpers.
 *
 * <p>The samples are the CC0 Kenney "Interface Sounds" pack (see
 * {@code desktopRuntime/resources/assets/minecraft/sounds/updraft/ui/}). They
 * are intentionally short and bright so a click still feels crisp at the small
 * volumes the client uses for menus.
 */
public final class ModSounds {
    private ModSounds() {}

    public static void click(Minecraft mc) {
        try {
            mc.getSoundHandler().play(SimpleSound.master(SoundEvents.UPDRAFT_UI_CLICK, 1.0F, 0.7F));
        } catch (Throwable ignored) {
            try { mc.getSoundHandler().play(SimpleSound.master(SoundEvents.UI_BUTTON_CLICK, 1.2F, 0.45F)); }
            catch (Throwable ignoredToo) { }
        }
    }

    public static void toggle(Minecraft mc, boolean on) {
        try {
            float pitch = on ? 1.08F : 0.92F;
            mc.getSoundHandler().play(SimpleSound.master(SoundEvents.UPDRAFT_UI_TOGGLE, pitch, 0.7F));
        } catch (Throwable ignored) {
            click(mc);
        }
    }

    public static void confirm(Minecraft mc) {
        try {
            mc.getSoundHandler().play(SimpleSound.master(SoundEvents.UPDRAFT_UI_CONFIRM, 1.0F, 0.65F));
        } catch (Throwable ignored) {
            click(mc);
        }
    }
}
