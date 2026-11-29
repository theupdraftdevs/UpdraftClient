package net.minecraft.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Draws the client title artwork (UPDRAFT over CLIENT).
 *
 * The textures are 1024x256 canvases with a lot of transparent padding, so the
 * opaque artwork bounds below are used instead of the vanilla atlas rects -
 * sampling the old rects would only show the top-left corner of the image.
 */
@OnlyIn(Dist.CLIENT)
public final class TitleLogo extends AbstractGui {
    private static final ResourceLocation LOGO = new ResourceLocation("textures/gui/title/minecraft.png");
    private static final ResourceLocation CLIENT = new ResourceLocation("textures/gui/title/edition.png");

    private static final float V0 = 0.0F;
    private static final float V1 = 176.0F / 256.0F;
    private static final float LOGO_U0 = 54.0F / 1024.0F;
    private static final float LOGO_U1 = 970.0F / 1024.0F;
    private static final float CLIENT_U0 = 138.0F / 1024.0F;
    private static final float CLIENT_U1 = 886.0F / 1024.0F;
    private static final float LOGO_ASPECT = (970.0F - 54.0F) / 176.0F;
    private static final float CLIENT_ASPECT = (886.0F - 138.0F) / 176.0F;

    public static final int LOGO_HEIGHT = 44;
    public static final int CLIENT_HEIGHT = 30;

    private TitleLogo() {
    }

    public static int logoWidth() {
        return Math.round(LOGO_HEIGHT * LOGO_ASPECT);
    }

    public static int clientWidth() {
        return Math.round(CLIENT_HEIGHT * CLIENT_ASPECT);
    }

    /** Total height of the stacked lockup, including the gap between the two plaques. */
    public static int totalHeight() {
        return LOGO_HEIGHT + 4 + CLIENT_HEIGHT;
    }

    /**
     * Draws the lockup centered on {@code centerX}, starting at {@code topY}.
     * Callers are expected to have set the texture tint with {@code GlStateManager.color4f}.
     */
    public static void drawLockup(int centerX, int topY) {
        blitCrop(LOGO, centerX - logoWidth() / 2, topY, logoWidth(), LOGO_HEIGHT,
                LOGO_U0, V0, LOGO_U1, V1);
        blitCrop(CLIENT, centerX - clientWidth() / 2, topY + LOGO_HEIGHT + 4, clientWidth(), CLIENT_HEIGHT,
                CLIENT_U0, V0, CLIENT_U1, V1);
    }

    private static void blitCrop(ResourceLocation texture, int x, int y, int width, int height,
                                 float u0, float v0, float u1, float v1) {
        Minecraft.getInstance().getTextureManager().bindTexture(texture);
        innerBlit(x, x + width, y, y + height, 0, u0, u1, v0, v1);
    }
}
