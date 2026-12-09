package net.minecraft.client.gui.theme;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Shared pieces for the world loading / working screens: the title logo, a
 * modern progress bar and a rotating hint chip along the bottom edge.
 */
@OnlyIn(Dist.CLIENT)
public final class LoadingOverlay extends AbstractGui {
    public static final ResourceLocation LOGO = new ResourceLocation("textures/gui/title/minecraft.png");
    private static final int LOGO_SRC_W = 256;
    private static final int LOGO_SRC_H = 64;

    private static final String[] TIPS = new String[] {
            "Hold Shift while placing blocks to sneak-build.",
            "Press F3 to toggle the debug overlay.",
            "You can move HUD modules from the Mods menu.",
            "Sprint into a 1-block gap to auto-jump.",
            "Right-click a bed to set your spawn point.",
            "Use a water bucket to safely descend cliffs.",
            "Torches prevent hostile mobs from spawning nearby.",
            "Press F5 to cycle between camera views.",
            "Shift-click items to move a whole stack at once.",
            "Bows deal more damage the longer you draw them.",
            "A shield blocks arrows and melee attacks.",
            "Name a mob with a name tag to keep it from despawning.",
            "Pistons can move most blocks, but not obsidian.",
            "Sleeping in a bed skips the night and sets your spawn.",
            "Enchanting a pickaxe with Fortune yields more ore.",
            "Fall damage is reduced by landing in water or hay.",
            "The Nether is eight times shorter than the Overworld.",
            "Brew a Potion of Fire Resistance before visiting the Nether."
    };

    private static final long TIP_MS = 7000L;

    private LoadingOverlay() {
    }

    /** Draws the client logo centred on {@code centerX}. */
    public static void renderLogo(int centerX, int top, int maxWidth, int maxHeight, float alpha) {
        if (alpha <= 0.0F || maxWidth <= 0 || maxHeight <= 0) {
            return;
        }
        float scale = Math.min(maxWidth / (float) LOGO_SRC_W, maxHeight / (float) LOGO_SRC_H);
        int drawW = Math.max(1, (int) (LOGO_SRC_W * scale));
        int drawH = Math.max(1, (int) (LOGO_SRC_H * scale));
        int x = centerX - drawW / 2;

        Minecraft.getInstance().getTextureManager().bindTexture(LOGO);
        GlStateManager.enableBlend();
        GlStateManager.enableAlphaTest();
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, alpha);
        blit(x, top, drawW, drawH, 0.0F, 0.0F, LOGO_SRC_W, LOGO_SRC_H, LOGO_SRC_W, LOGO_SRC_H);
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** Logo height for a given max height, used to lay out the rest of the screen. */
    public static int logoHeightForWidth(int maxWidth, int maxHeight) {
        float scale = Math.min(maxWidth / (float) LOGO_SRC_W, maxHeight / (float) LOGO_SRC_H);
        return Math.max(1, (int) (LOGO_SRC_H * scale));
    }

    public static String tipFor(long millis) {
        int index = (int) ((millis / TIP_MS) % TIPS.length);
        if (index < 0) {
            index = 0;
        }
        return TIPS[index];
    }

    public static float tipFade(long millis) {
        long phase = millis % TIP_MS;
        float fadeIn = MathHelper.clamp(phase / 450.0F, 0.0F, 1.0F);
        float fadeOut = MathHelper.clamp((TIP_MS - phase) / 450.0F, 0.0F, 1.0F);
        return Math.min(fadeIn, fadeOut);
    }

    /**
     * A small frosted chip with the rotating hint, centred at {@code centerX}.
     * Returns the chip height so callers can stack other elements beneath it.
     */
    public static int renderTip(int centerX, int y, int maxWidth, long millis, float alpha) {
        Minecraft mc = Minecraft.getInstance();
        String tip = tipFor(millis);
        int chipAlpha = (int) (MathHelper.clamp(alpha, 0.0F, 1.0F) * tipFade(millis) * 255.0F);
        if (chipAlpha <= 3) {
            return 0;
        }
        String label = "TIP";
        int labelW = mc.fontRenderer.getStringWidth(label);
        int textW = mc.fontRenderer.getStringWidth(tip);
        int chipW = Math.min(maxWidth, labelW + textW + 30);
        int chipH = 20;
        int x = centerX - chipW / 2;

        pill(x, y, chipW, chipH, (chipAlpha / 2 << 24) | 0x05090D);
        outline(x, y, chipW, chipH, ((int) (chipAlpha * 0.7F) << 24) | 0x26332E);

        int labelColor = (((int) (chipAlpha * 0.9F)) << 24) | 0x8FCBB6;
        int textColor = (chipAlpha << 24) | 0xDCE8E2;
        mc.fontRenderer.drawStringWithShadow(label, (float) (x + 10), (float) (y + 6), labelColor);
        String shown = mc.fontRenderer.trimStringToWidth(tip, chipW - labelW - 26);
        mc.fontRenderer.drawStringWithShadow(shown, (float) (x + 10 + labelW + 8), (float) (y + 6), textColor);
        return chipH;
    }

    private static void pill(int x, int y, int w, int h, int color) {
        fill(x + 2, y, x + w - 2, y + 1, color);
        fill(x + 1, y + 1, x + w - 1, y + 2, color);
        fill(x, y + 2, x + w, y + h - 2, color);
        fill(x + 1, y + h - 2, x + w - 1, y + h - 1, color);
        fill(x + 2, y + h - 1, x + w - 2, y + h, color);
    }

    private static void outline(int x, int y, int w, int h, int color) {
        fill(x + 2, y, x + w - 2, y + 1, color);
        fill(x, y + 2, x + 1, y + h - 2, color);
        fill(x + w - 1, y + 2, x + w, y + h - 2, color);
        fill(x + 2, y + h - 1, x + w - 2, y + h, color);
    }
}
