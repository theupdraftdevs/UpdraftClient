package net.minecraft.client.gui;

import com.mojang.blaze3d.platform.GlStateManager;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.NativeImage;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.resources.data.TextureMetadataSection;
import net.minecraft.resources.*;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class ResourceLoadProgressGui extends LoadingGui {
   private static final ResourceLocation MOJANG_LOGO_TEXTURE = new ResourceLocation("textures/gui/title/mojang.png");
   private static final int LOGO_TEXTURE_WIDTH = 1020;
   private static final int LOGO_TEXTURE_HEIGHT = 190;
   private static final int PROGRESS_BAR_HEIGHT = 10;
   private static final int LOGO_TO_BAR_GAP = 16;
   private final Minecraft mc;
   private final IAsyncReloader asyncReloader;
   private final Runnable completedCallback;
   private final boolean reloading;
   private float field_212978_f;
   private long field_212979_g = -1L;
   private long field_212980_h = -1L;

   public ResourceLoadProgressGui(Minecraft mc, IAsyncReloader p_i51112_2_, Runnable completedCallback, boolean reloading) {
      this.mc = mc;
      this.asyncReloader = p_i51112_2_;
      this.completedCallback = completedCallback;
      this.reloading = reloading;
   }

   public static void loadLogoTexture(Minecraft mc) {
      mc.getTextureManager().loadTexture(MOJANG_LOGO_TEXTURE, new ResourceLoadProgressGui.MojangLogoTexture());
      net.minecraft.client.gui.theme.LoadingBackground.loadTexture(mc);
   }

   public void render(int p_render_1_, int p_render_2_, float p_render_3_) {
      int i = this.mc.mainWindow.getScaledWidth();
      int j = this.mc.mainWindow.getScaledHeight();
      long k = Util.milliTime();
      if (this.reloading && (this.asyncReloader.asyncPartDone() || this.mc.currentScreen != null) && this.field_212980_h == -1L) {
         this.field_212980_h = k;
      }

      float f = this.field_212979_g > -1L ? (float)(k - this.field_212979_g) / 1000.0F : -1.0F;
      float f1 = this.field_212980_h > -1L ? (float)(k - this.field_212980_h) / 500.0F : -1.0F;
      float f2;
      if (f >= 1.0F) {
         if (this.mc.currentScreen != null) {
            this.mc.currentScreen.render(0, 0, p_render_3_);
         }

         f2 = 1.0F - MathHelper.clamp(f - 1.0F, 0.0F, 1.0F);
      } else if (this.reloading) {
         if (this.mc.currentScreen != null && f1 < 1.0F) {
            this.mc.currentScreen.render(p_render_1_, p_render_2_, p_render_3_);
         }

         f2 = MathHelper.clamp(f1, 0.0F, 1.0F);
      } else {
         f2 = 1.0F;
      }

      if (f2 > 0.0F) {
         net.minecraft.client.gui.theme.LoadingBackground.renderCover(i, j, f2);
      }

      int logoHeight = MathHelper.clamp((int) ((float) j * 0.18F), 24, 72);
      int logoWidth = logoHeight * LOGO_TEXTURE_WIDTH / LOGO_TEXTURE_HEIGHT;
      if (logoWidth > i - 40) {
         logoWidth = i - 40;
         logoHeight = logoWidth * LOGO_TEXTURE_HEIGHT / LOGO_TEXTURE_WIDTH;
      }
      int barWidth = Math.min(300, Math.max(120, i - 80));
      int groupTop = (j - (logoHeight + LOGO_TO_BAR_GAP + PROGRESS_BAR_HEIGHT)) / 2;
      int logoX = (i - logoWidth) / 2;
      int logoY = groupTop;
      int barX = (i - barWidth) / 2;
      int barY = groupTop + logoHeight + LOGO_TO_BAR_GAP;

      if (f2 > 0.0F) {
         this.mc.getTextureManager().bindTexture(MOJANG_LOGO_TEXTURE);
         GlStateManager.enableBlend();
         GlStateManager.color4f(1.0F, 1.0F, 1.0F, f2);
         innerBlit(logoX, logoX + logoWidth, logoY, logoY + logoHeight, 0, 0.0F, 1.0F, 0.0F, 1.0F);
         GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
      }

      float f3 = this.asyncReloader.estimateExecutionSpeed();
      this.field_212978_f = this.field_212978_f * 0.95F + f3 * 0.050000012F;
      if (f < 1.0F) {
         net.minecraft.client.gui.theme.ClientTheme.renderProgressBar(barX, barY, barWidth, PROGRESS_BAR_HEIGHT,
                 this.field_212978_f, 1.0F - MathHelper.clamp(f, 0.0F, 1.0F));
      }

      if (f >= 2.0F) {
         this.mc.setLoadingGui((LoadingGui)null);
      }

      if (this.field_212979_g == -1L && this.asyncReloader.fullyDone() && (!this.reloading || f1 >= 2.0F)) {
         this.asyncReloader.join();
         this.field_212979_g = Util.milliTime();
         this.completedCallback.run();
         if (this.mc.currentScreen != null) {
            this.mc.currentScreen.init(this.mc, this.mc.mainWindow.getScaledWidth(), this.mc.mainWindow.getScaledHeight());
         }
      }

   }



   public boolean isPauseScreen() {
      return true;
   }

   @OnlyIn(Dist.CLIENT)
   static class MojangLogoTexture extends SimpleTexture {
      public MojangLogoTexture() {
         super(ResourceLoadProgressGui.MOJANG_LOGO_TEXTURE);
      }

      protected SimpleTexture.TextureData func_215246_b(IResourceManager resourceManager) {
         try {
            IResource resource = resourceManager.getResource(this.textureLocation);
            if (resource != null) {
               NativeImage nativeImage = NativeImage.read(resource.getInputStream());
               if (nativeImage != null) {
                  return new SimpleTexture.TextureData((TextureMetadataSection)null, nativeImage);
               }
            }
         } catch (Exception e) {
         }
         return new SimpleTexture.TextureData((IOException) new IOException("Failed to load texture"));
      }
   }
}
