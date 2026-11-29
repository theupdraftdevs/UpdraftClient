package net.minecraft.client.gui.theme;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Shared look for every client screen: a dark, pixel-stepped palette with a
 * single neon accent used for borders, glows and hover states.
 *
 * Everything is drawn from 1px-aligned rectangles, so the glow reads as chunky
 * pixel art instead of a smooth blur. All rectangles of one drawing call are
 * batched into a single vertex buffer to keep the extra detail nearly free.
 */
@OnlyIn(Dist.CLIENT)
public final class ClientTheme {
    /** Signature color used for borders, glows and hovered text. */
    public static final int ACCENT = 0xFF35EFCB;

    public static final int BACKDROP_TOP = 0xFF05070A;
    public static final int BACKDROP_BOTTOM = 0xFF0D141B;

    public static final int PANEL_FILL = 0xF20A0F14;
    public static final int PANEL_BORDER = 0xFF1B2A34;

    public static final int BUTTON_FILL = 0xFF0E161D;
    public static final int BUTTON_FILL_HOVER = 0xFF16232C;
    public static final int BUTTON_FILL_DISABLED = 0xFF0A0E12;
    public static final int BUTTON_BORDER = 0xFF22333D;
    public static final int BUTTON_BORDER_DISABLED = 0xFF161D23;

    public static final int TEXT = 0xFFE3F6F2;
    public static final int TEXT_HOVER = ACCENT;
    public static final int TEXT_DISABLED = 0xFF4C5A63;

    private static final int BACKDROP_BANDS = 16;
    private static final int SHEEN_BANDS = 10;
    private static final int GLOW_LAYERS = 3;

    private ClientTheme() {
    }

    /* ------------------------------------------------------------------ */
    /* background                                                          */
    /* ------------------------------------------------------------------ */

    /**
     * Replaces the scrolling dirt texture on every screen without a world.
     * Translucent on purpose: whatever sits behind the screen (panorama, world)
     * still shows through, with a glossy sheen over the top third.
     */
    public static void renderBackdrop(int width, int height) {
        begin();

        for (int i = 0; i < BACKDROP_BANDS; ++i) {
            int y0 = i * height / BACKDROP_BANDS;
            int y1 = (i + 1) * height / BACKDROP_BANDS;
            rect(0, y0, width, y1,
                    withAlpha(lerp(BACKDROP_TOP, BACKDROP_BOTTOM, i / (float) (BACKDROP_BANDS - 1)), 0.72F));
        }

        // stepped sheen: a glass-like highlight that dies out down the screen
        int sheenHeight = height / 3;
        for (int i = 0; i < SHEEN_BANDS; ++i) {
            int y0 = i * sheenHeight / SHEEN_BANDS;
            int y1 = (i + 1) * sheenHeight / SHEEN_BANDS;
            float fade = 1.0F - i / (float) SHEEN_BANDS;
            rect(0, y0, width, y1, withAlpha(0xFFFFFF, 0.045F * fade * fade));
        }

        // bright lip along the top and a soft reflection at the bottom
        rect(0, 0, width, 1, withAlpha(0xFFFFFF, 0.22F));
        rect(0, height - 2, width, height, withAlpha(0xFFFFFF, 0.07F));

        // stepped halo behind the center column where menu buttons sit
        int cx = width / 2;
        int cy = height / 2;
        for (int i = 8; i >= 1; --i) {
            int pad = i * 12;
            rect(cx - 120 - pad, cy - 96 - pad, cx + 120 + pad, cy + 96 + pad, withAlpha(ACCENT, 0.005F * i));
        }

        end();
    }

    /**
     * Used on top of an existing scene (main menu panorama, in-game pause) to
     * pull the background back so the accent can read.
     */
    public static void renderDim(int width, int height) {
        begin();
        for (int i = 0; i < BACKDROP_BANDS; ++i) {
            int y0 = i * height / BACKDROP_BANDS;
            int y1 = (i + 1) * height / BACKDROP_BANDS;
            rect(0, y0, width, y1, withAlpha(0xFF06090C, 0.55F + 0.03F * i));
        }
        end();
    }

    /* ------------------------------------------------------------------ */
    /* panels                                                             */
    /* ------------------------------------------------------------------ */

    public static void renderPanel(int x, int y, int width, int height) {
        begin();
        glowFrame(x, y, width, height, ACCENT, GLOW_LAYERS, 200);
        rect(x, y, x + width, y + height, PANEL_FILL);
        outline(x, y, width, height, PANEL_BORDER);
        // accent pip in the top-left corner: one bright detail per panel
        rect(x, y, x + 3, y + 1, ACCENT);
        rect(x, y, x + 1, y + 3, ACCENT);
        end();
    }

    /* ------------------------------------------------------------------ */
    /* widgets                                                            */
    /* ------------------------------------------------------------------ */

    /**
     * Draws a themed button body. {@code alpha} follows {@code Widget.alpha}.
     */
    public static void renderButton(int x, int y, int width, int height, boolean hovered, boolean active, float alpha) {
        int fill = !active ? BUTTON_FILL_DISABLED : (hovered ? BUTTON_FILL_HOVER : BUTTON_FILL);
        int border = !active ? BUTTON_BORDER_DISABLED : (hovered ? ACCENT : BUTTON_BORDER);

        begin();
        if (active && hovered) {
            glowFrame(x, y, width, height, ACCENT, GLOW_LAYERS, 255);
        }
        rect(x, y, x + width, y + height, withAlpha(fill, alpha));
        outline(x, y, width, height, withAlpha(border, alpha));

        if (active && hovered) {
            // 2px corner brackets: cheap pixel-art detail on the hovered button
            int c = withAlpha(ACCENT, alpha);
            rect(x + 1, y + 1, x + 4, y + 2, c);
            rect(x + 1, y + 1, x + 2, y + 4, c);
            rect(x + width - 4, y + 1, x + width - 1, y + 2, c);
            rect(x + width - 2, y + 1, x + width - 1, y + 4, c);
            rect(x + 1, y + height - 2, x + 4, y + height - 1, c);
            rect(x + 1, y + height - 4, x + 2, y + height - 1, c);
            rect(x + width - 4, y + height - 2, x + width - 1, y + height - 1, c);
            rect(x + width - 2, y + height - 4, x + width - 1, y + height - 1, c);
        }
        end();
    }

    /**
     * Loading bar: accent fill over a dark well, with the same glow as panels.
     */
    public static void renderProgressBar(int x, int y, int width, int height, float progress, float alpha) {
        float clamped = progress < 0.0F ? 0.0F : (progress > 1.0F ? 1.0F : progress);
        int filled = (int) ((width - 2) * clamped);

        begin();
        glowFrame(x, y, width, height, ACCENT, GLOW_LAYERS, (int) (170.0F * alpha));
        rect(x, y, x + width, y + height, withAlpha(0xCC05090C, alpha));
        outline(x, y, width, height, withAlpha(BUTTON_BORDER, alpha));
        if (filled > 0) {
            rect(x + 1, y + 1, x + 1 + filled, y + height - 1, withAlpha(ACCENT, alpha));
            // 1px gloss on top of the fill
            rect(x + 1, y + 1, x + 1 + filled, y + 2, withAlpha(0xFFFFFF, alpha * 0.55F));
        }
        end();
    }

    public static int buttonTextColor(boolean hovered, boolean active) {
        if (!active) {
            return TEXT_DISABLED;
        }
        return hovered ? TEXT_HOVER : TEXT;
    }

    /**
     * Slider progress + knob, drawn on top of the themed button body.
     */
    public static void renderSliderHandle(int x, int y, int width, int height, double value, boolean hovered, float alpha) {
        int knobWidth = 8;
        int knobX = x + (int) (value * (double) (width - knobWidth));

        begin();
        int accent = withAlpha(ACCENT, alpha * (hovered ? 1.0F : 0.7F));
        rect(x + 1, y + height - 3, knobX, y + height - 1, accent);
        rect(knobX, y + 1, knobX + knobWidth, y + height - 1, withAlpha(BUTTON_FILL_HOVER, alpha));
        outline(knobX, y + 1, knobWidth, height - 2, withAlpha(ACCENT, alpha));
        end();
    }

    /* ------------------------------------------------------------------ */
    /* internals                                                          */
    /* ------------------------------------------------------------------ */

    private static void outline(int x, int y, int width, int height, int color) {
        rect(x, y, x + width, y + 1, color);
        rect(x, y + height - 1, x + width, y + height, color);
        rect(x, y + 1, x + 1, y + height - 1, color);
        rect(x + width - 1, y + 1, x + width, y + height - 1, color);
    }

    /** Concentric 1px outlines, brightest nearest the rect. */
    private static void glowFrame(int x, int y, int width, int height, int color, int layers, int baseAlpha) {
        for (int i = 1; i <= layers; ++i) {
            int a = baseAlpha / (i * 2);
            if (a > 0) {
                outline(x - i, y - i, width + i * 2, height + i * 2, withAlpha(color, a / 255.0F));
            }
        }
    }

    private static int withAlpha(int argb, float multiplier) {
        int a = (int) (((argb >>> 24) & 0xFF) * multiplier);
        if (a < 0) {
            a = 0;
        } else if (a > 255) {
            a = 255;
        }
        return (a << 24) | (argb & 0xFFFFFF);
    }

    private static int lerp(int from, int to, float t) {
        int a = (int) (((from >>> 24) & 0xFF) + (((to >>> 24) & 0xFF) - ((from >>> 24) & 0xFF)) * t);
        int r = (int) (((from >>> 16) & 0xFF) + (((to >>> 16) & 0xFF) - ((from >>> 16) & 0xFF)) * t);
        int g = (int) (((from >>> 8) & 0xFF) + (((to >>> 8) & 0xFF) - ((from >>> 8) & 0xFF)) * t);
        int b = (int) ((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /** Single batched quad, ordered like {@code AbstractGui.fill}. */
    private static void rect(int x1, int y1, int x2, int y2, int argb) {
        if (x1 >= x2 || y1 >= y2) {
            return;
        }

        float a = (float) (argb >>> 24 & 255) / 255.0F;
        float r = (float) (argb >>> 16 & 255) / 255.0F;
        float g = (float) (argb >>> 8 & 255) / 255.0F;
        float b = (float) (argb & 255) / 255.0F;

        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        buffer.pos(x1, y2, 0.0D).color(r, g, b, a).endVertex();
        buffer.pos(x2, y2, 0.0D).color(r, g, b, a).endVertex();
        buffer.pos(x2, y1, 0.0D).color(r, g, b, a).endVertex();
        buffer.pos(x1, y1, 0.0D).color(r, g, b, a).endVertex();
    }

    private static void begin() {
        GlStateManager.disableLighting();
        GlStateManager.disableFog();
        GlStateManager.disableDepthTest();
        GlStateManager.disableAlphaTest();
        GlStateManager.enableBlend();
        GlStateManager.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.disableTexture();
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
        Tessellator.getInstance().getBuffer().begin(7, DefaultVertexFormats.POSITION_COLOR);
    }

    private static void end() {
        Tessellator.getInstance().draw();
        GlStateManager.enableTexture();
        GlStateManager.enableAlphaTest();
        GlStateManager.disableBlend();
        GlStateManager.enableDepthTest();
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
