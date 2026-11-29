package net.minecraft.client.gui.theme;

import com.mojang.blaze3d.platform.GlStateManager;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.renderer.texture.NativeImage;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * The client's full-screen artwork, shared by the loading screen and the main
 * menu. Drawn as a cover-crop so the image keeps its aspect ratio at any
 * resolution - only the overflowing edge is cut, the center stays centered.
 */
@OnlyIn(Dist.CLIENT)
public final class LoadingBackground extends AbstractGui {
    public static final ResourceLocation TEXTURE = new ResourceLocation("textures/gui/title/loading_background.png");

    private static int imageWidth = 2048;
    private static int imageHeight = 1024;

    private LoadingBackground() {
    }

    /** Registers the texture and remembers its real size for the crop math. */
    public static void loadTexture(Minecraft mc) {
        mc.getTextureManager().loadTexture(TEXTURE, new LoadingBackground.Texture());
    }

    public static void renderCover(int screenWidth, int screenHeight, float alpha) {
        float imageAspect = (float) imageWidth / (float) imageHeight;
        float screenAspect = (float) screenWidth / (float) screenHeight;
        float u0 = 0.0F;
        float u1 = 1.0F;
        float v0 = 0.0F;
        float v1 = 1.0F;
        if (screenAspect > imageAspect) {
            float visible = imageAspect / screenAspect;
            v0 = (1.0F - visible) * 0.5F;
            v1 = 1.0F - v0;
        } else {
            float visible = screenAspect / imageAspect;
            u0 = (1.0F - visible) * 0.5F;
            u1 = 1.0F - u0;
        }

        Minecraft.getInstance().getTextureManager().bindTexture(TEXTURE);
        GlStateManager.enableBlend();
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, alpha);
        innerBlit(0, screenWidth, 0, screenHeight, 0, u0, u1, v0, v1);
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    @OnlyIn(Dist.CLIENT)
    private static class Texture extends SimpleTexture {
        Texture() {
            super(LoadingBackground.TEXTURE);
        }

        protected SimpleTexture.TextureData func_215246_b(IResourceManager resourceManager) {
            SimpleTexture.TextureData data = SimpleTexture.TextureData.func_217799_a(resourceManager, this.textureLocation);
            try {
                NativeImage image = data.func_217800_b();
                if (image != null && image.getWidth() > 0 && image.getHeight() > 0) {
                    LoadingBackground.imageWidth = image.getWidth();
                    LoadingBackground.imageHeight = image.getHeight();
                }
            } catch (IOException e) {
                // keep the defaults, the renderer crops with whatever it has
            }
            return data;
        }
    }
}
