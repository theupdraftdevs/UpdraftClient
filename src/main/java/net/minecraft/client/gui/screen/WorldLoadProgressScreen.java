package net.minecraft.client.gui.screen;

import com.mojang.blaze3d.platform.GlStateManager;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenCustomHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.client.gui.chat.NarratorChatListener;
import net.minecraft.client.gui.theme.ClientTheme;
import net.minecraft.client.gui.theme.LoadingBackground;
import net.minecraft.client.gui.theme.LoadingOverlay;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.listener.TrackingChunkStatusListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class WorldLoadProgressScreen extends Screen {
    private final TrackingChunkStatusListener field_213040_a;
    private long field_213041_b = -1L;
    private static final Object2IntMap<ChunkStatus> COLORS = Util.make(new Object2IntOpenHashMap<>(), (p_213039_0_) -> {
        p_213039_0_.defaultReturnValue(0);
        p_213039_0_.put(ChunkStatus.EMPTY, 5526612);
        p_213039_0_.put(ChunkStatus.STRUCTURE_STARTS, 10066329);
        p_213039_0_.put(ChunkStatus.STRUCTURE_REFERENCES, 6250897);
        p_213039_0_.put(ChunkStatus.BIOMES, 8434258);
        p_213039_0_.put(ChunkStatus.NOISE, 13750737);
        p_213039_0_.put(ChunkStatus.SURFACE, 7497737);
        p_213039_0_.put(ChunkStatus.CARVERS, 7169628);
        p_213039_0_.put(ChunkStatus.LIQUID_CARVERS, 3159410);
        p_213039_0_.put(ChunkStatus.FEATURES, 2213376);
        p_213039_0_.put(ChunkStatus.LIGHT, 13421772);
        p_213039_0_.put(ChunkStatus.SPAWN, 15884384);
        p_213039_0_.put(ChunkStatus.HEIGHTMAPS, 15658734);
        p_213039_0_.put(ChunkStatus.FULL, 16777215);
    });
    private static Object2IntOpenCustomHashMap<ChunkStatus> COLORS_FAST;
    private static final int NULL_STATUS_COLOR = -16777216;
    private static final int DEFAULT_STATUS_COLOR = -16772609;

    public WorldLoadProgressScreen(TrackingChunkStatusListener p_i51113_1_) {
        super(NarratorChatListener.field_216868_a);
        this.field_213040_a = p_i51113_1_;
    }

    public boolean shouldCloseOnEsc() {
        return false;
    }

    public void removed() {
        NarratorChatListener.INSTANCE.func_216864_a(I18n.format("narrator.loading.done"));
    }

    public void render(int p_render_1_, int p_render_2_, float p_render_3_) {
        long now = Util.milliTime();
        int percent = MathHelper.clamp(this.field_213040_a.getPercentDone(), 0, 100);
        String s = percent + "%";
        if (now - this.field_213041_b > 2000L) {
            this.field_213041_b = now;
            NarratorChatListener.INSTANCE.func_216864_a((new TranslationTextComponent("narrator.loading", s)).getString());
        }

        LoadingBackground.renderBlurredCover(this.width, this.height, 1.0F);

        int logoMaxH = MathHelper.clamp((int) ((float) this.height * 0.17F), 28, 66);
        int logoMaxW = Math.min(this.width - 80, 420);
        int logoH = LoadingOverlay.logoHeightForWidth(logoMaxW, logoMaxH);
        int barW = Math.min(330, Math.max(140, this.width - 100));
        int barH = 10;
        int blockH = logoH + 18 + 12 + 16 + barH + 10 + 10;
        int top = Math.max(30, (this.height - blockH) / 2 - this.height / 12);
        int cx = this.width / 2;

        LoadingOverlay.renderLogo(cx, top, logoMaxW, logoMaxH, 1.0F);

        int y = top + logoH + 18;
        this.drawCenteredString(this.font, I18n.format("menu.loadingLevel"), cx, y, 0xA8B8B1);
        y += 16;
        ClientTheme.renderProgressBar(cx - barW / 2, y, barW, barH, percent / 100.0F, 1.0F);
        y += barH + 10;
        this.drawCenteredString(this.font, s, cx, y, 0xFFE3F6F2);

        LoadingOverlay.renderTip(cx, this.height - 44, this.width - 48, now, 1.0F);
    }

    public static void func_213038_a(TrackingChunkStatusListener p_213038_0_, int p_213038_1_, int p_213038_2_, int p_213038_3_, int p_213038_4_) {
        if (COLORS_FAST == null) {
            COLORS_FAST = new Object2IntOpenCustomHashMap<>(COLORS.size(), Util.identityHashStrategy());
            COLORS_FAST.put(null, NULL_STATUS_COLOR);
            COLORS.object2IntEntrySet()
                    .forEach(entry -> COLORS_FAST.put(entry.getKey(), entry.getIntValue() | -16777216));
        }

        Tessellator tessellator = Tessellator.getInstance();

        GlStateManager.enableBlend();
        GlStateManager.disableTexture();
        GlStateManager.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
                GlStateManager.DestFactor.ZERO);

        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(7, DefaultVertexFormats.POSITION_COLOR);

        int i = p_213038_3_ + p_213038_4_;
        int j = p_213038_0_.getDiameter();
        int k = j * i - p_213038_4_;
        int l = p_213038_0_.func_219523_d();
        int i1 = l * i - p_213038_4_;
        int j1 = p_213038_1_ - i1 / 2;
        int k1 = p_213038_2_ - i1 / 2;
        int l1 = k / 2 + 1;
        if (p_213038_4_ != 0) {
            addRect(buffer, p_213038_1_ - l1, p_213038_2_ - l1, p_213038_1_ - l1 + 1,
                    p_213038_2_ + l1, DEFAULT_STATUS_COLOR);
            addRect(buffer, p_213038_1_ + l1 - 1, p_213038_2_ - l1, p_213038_1_ + l1,
                    p_213038_2_ + l1, DEFAULT_STATUS_COLOR);
            addRect(buffer, p_213038_1_ - l1, p_213038_2_ - l1, p_213038_1_ + l1,
                    p_213038_2_ - l1 + 1, DEFAULT_STATUS_COLOR);
            addRect(buffer, p_213038_1_ - l1, p_213038_2_ + l1 - 1, p_213038_1_ + l1,
                    p_213038_2_ + l1, DEFAULT_STATUS_COLOR);
        }

        ChunkStatus previousStatus = null;
        int previousColor = NULL_STATUS_COLOR;
        for (int j2 = 0; j2 < l; ++j2) {
            int l2 = j1 + j2 * i;
            for (int k2 = 0; k2 < l; ++k2) {
                int i3 = k1 + k2 * i;

                ChunkStatus chunkstatus = p_213038_0_.func_219525_a(j2, k2);
                int color;

                if (previousStatus == chunkstatus) {
                    color = previousColor;
                } else {
                    color = COLORS_FAST.getInt(chunkstatus);

                    previousStatus = chunkstatus;
                    previousColor = color;
                }

                addRect(buffer, l2, i3, l2 + p_213038_3_, i3 + p_213038_3_, color);
            }
        }

        tessellator.draw();

        GlStateManager.enableTexture();
        GlStateManager.disableBlend();
    }

    private static void addRect(BufferBuilder buffer, int x1, int y1, int x2, int y2, int color) {
        int alpha = color >> 24 & 255;
        int red = color >> 16 & 255;
        int green = color >> 8 & 255;
        int blue = color & 255;

        buffer.pos((double)x1, (double)y2, 0.0D).color(red, green, blue, alpha).endVertex();
        buffer.pos((double)x2, (double)y2, 0.0D).color(red, green, blue, alpha).endVertex();
        buffer.pos((double)x2, (double)y1, 0.0D).color(red, green, blue, alpha).endVertex();
        buffer.pos((double)x1, (double)y1, 0.0D).color(red, green, blue, alpha).endVertex();
    }
}
