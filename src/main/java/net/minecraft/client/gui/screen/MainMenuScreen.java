package net.minecraft.client.gui.screen;

import com.mojang.blaze3d.platform.GlStateManager;
import net.eymenwsmc.Util;
import net.eymenwsmc.gui.UpdateOverlay;
import net.eymenwsmc.java.CompletableFuture;
import net.eymenwsmc.network.NetworkHandler;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.EaglercraftVersion;
import net.lax1dude.eaglercraft.Mouse;
import net.lax1dude.eaglercraft.internal.EnumCursorType;
import net.lax1dude.eaglercraft.profile.GuiScreenEditProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.renderer.RenderSkybox;
import net.minecraft.client.renderer.RenderSkyboxCube;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.concurrent.Executor;

/** Updraft main menu – panorama, title, icon + label buttons. */
@OnlyIn(Dist.CLIENT)
public class MainMenuScreen extends Screen {

    private static final String DISCORD_URL = "https://dsc.gg/updraft";
    private static final String DISCORD_TEXT = "dsc.gg/updraft";
    private static final int ACCENT = 0x2C4BFF;

    private static final int BUTTON_W = 200;
    private static final int BUTTON_H = 22;
    private static final int GAP = 5;
    private static final int ICON_SIZE = 14;

    public static final RenderSkyboxCube PANORAMA_RESOURCES =
            new RenderSkyboxCube(new ResourceLocation("textures/gui/title/background/panorama"));

    private final RenderSkybox panorama = new RenderSkybox(PANORAMA_RESOURCES);
    private final boolean fadeIn;
    private long firstRenderTime;

    private UpdateOverlay updateOverlay;
    private boolean updateCheckRequested;

    public MainMenuScreen() {
        this(false);
    }

    public MainMenuScreen(boolean fadeIn) {
        super(new TranslationTextComponent("narrator.screen.title"));
        this.fadeIn = fadeIn;
    }

    public static CompletableFuture<Void> loadAsync(TextureManager textures, Executor executor) {
        return CompletableFuture.allOf(PANORAMA_RESOURCES.loadAsync(textures, executor));
    }

    @Override
    protected void init() {
        int left = this.width / 2 - BUTTON_W / 2;
        int top = Math.max(72, this.height / 2 - 48);
        int row = BUTTON_H + GAP;
        int half = (BUTTON_W - GAP) / 2;
        int right = left + half + GAP;

        // Primary actions
        this.addButton(new IconButton(left, top, BUTTON_W, Glyph.PLAY, I18n.format("menu.singleplayer"),
                b -> this.mc.displayGuiScreen(new WorldSelectionScreen(this))));
        this.addButton(new IconButton(left, top + row, BUTTON_W, Glyph.MORE, I18n.format("menu.multiplayer"),
                b -> this.mc.displayGuiScreen(new MultiplayerScreen(this))));

        // Secondary row
        this.addButton(new IconButton(left, top + row * 2, half, Glyph.SLIDERS, "Mods",
                b -> this.mc.displayGuiScreen(new ModsScreen(this))));
        this.addButton(new IconButton(right, top + row * 2, half, Glyph.GEAR, "Options",
                b -> this.mc.displayGuiScreen(new OptionsScreen(this, this.mc.gameSettings))));

        // Tertiary row
        this.addButton(new IconButton(left, top + row * 3, half, Glyph.IMAGE, "Profile",
                b -> this.mc.displayGuiScreen(new GuiScreenEditProfile(this))));
        this.addButton(new IconButton(right, top + row * 3, half, Glyph.CLOSE, "Quit",
                b -> this.mc.shutdown()));

        // Discord – top-right icon button
        this.addButton(new IconOnlyButton(this.width - 32, 8, Glyph.DISCORD,
                b -> EagRuntime.openLink(DISCORD_URL)));

        if (this.updateOverlay == null) {
            this.updateOverlay = new UpdateOverlay();
        }
        this.addButton(this.updateOverlay.getDownloadButton());
        this.updateCheckRequested = false;
    }

    @Override
    public void tick() {
        NetworkHandler.tick();
        if (!this.updateCheckRequested) {
            if (NetworkHandler.isConnected()) {
                NetworkHandler.requestVersionCheck();
                this.updateCheckRequested = true;
            } else if (!NetworkHandler.isConnecting) {
                NetworkHandler.connect();
            }
        }
        if (NetworkHandler.versionCheckDone && this.updateOverlay != null) {
            this.updateOverlay.setUpdateAvailable(Util.checkForUpdates());
        }
    }

    @Override
    public void render(int mouseX, int mouseY, float partialTicks) {
        if (this.firstRenderTime == 0L) {
            this.firstRenderTime = net.minecraft.util.Util.milliTime();
        }
        float fade = this.fadeIn
                ? MathHelper.clamp((net.minecraft.util.Util.milliTime() - this.firstRenderTime) / 1000.0F, 0.05F, 1.0F)
                : 1.0F;

        GlStateManager.disableAlphaTest();
        GlStateManager.enableBlend();
        this.panorama.render(partialTicks, fade);
        GlStateManager.enableAlphaTest();
        GlStateManager.enableBlend();
        this.fillGradient(0, 0, this.width, this.height, 0x660A0E18, 0xB00A0E18);

        int alpha = MathHelper.ceil(fade * 255.0F) << 24;
        int top = Math.max(72, this.height / 2 - 48);

        // Title
        GlStateManager.pushMatrix();
        GlStateManager.translatef(this.width / 2.0F, top - 48.0F, 0.0F);
        GlStateManager.scalef(3.2F, 3.2F, 1.0F);
        this.drawCenteredString(this.font, "UPDRAFT", 0, 0, 0xFFFFFF | alpha);
        GlStateManager.popMatrix();

        // Accent underline
        fill(this.width / 2 - 18, top - 18, this.width / 2 + 18, top - 16, ACCENT | alpha);

        // Footer
        this.drawString(this.font, "Updraft " + EaglercraftVersion.projectForkVersion,
                6, this.height - 12, 0xAAB4C4 | alpha);
        this.drawString(this.font, DISCORD_TEXT,
                this.width - this.font.getStringWidth(DISCORD_TEXT) - 6, this.height - 12, 0xAAB4C4 | alpha);

        for (net.minecraft.client.gui.widget.Widget widget : this.buttons) {
            widget.setAlpha(fade);
        }
        super.render(mouseX, mouseY, partialTicks);
        if (this.updateOverlay != null) {
            this.updateOverlay.render(mouseX, mouseY, partialTicks);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    // ──────────────────────────────────────────────────────────────
    // Nested Glyph enum (icons)
    // ──────────────────────────────────────────────────────────────
    private enum Glyph {
        DISCORD, BELL, SLIDERS, GEAR, MORE, FULLSCREEN, CLOSE,
        PLAY, PREV, NEXT, IMAGE, SOUND, MUTED;

        private static final ResourceLocation SHEET =
                new ResourceLocation("textures/gui/title/updraft_icons.png");

        void draw(int x, int y, int size, int color) {
            float a = (color >>> 24) / 255.0F;
            float r = (color >> 16 & 255) / 255.0F;
            float g = (color >> 8 & 255) / 255.0F;
            float b = (color & 255) / 255.0F;

            Minecraft.getInstance().getTextureManager().bindTexture(SHEET);
            GlStateManager.enableBlend();
            GlStateManager.color4f(r, g, b, a);
            AbstractGui.blit(x, y, size, size, ordinal() * 64.0F, 0.0F, 64, 64, 832, 64);
            GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    // ──────────────────────────────────────────────────────────────
    // Icon + label button
    // ──────────────────────────────────────────────────────────────
    private class IconButton extends Button {

        private final Glyph glyph;

        IconButton(int x, int y, int width, Glyph glyph, String label, Button.IPressable action) {
            super(x, y, width, BUTTON_H, label, action);
            this.glyph = glyph;
        }

        @Override
        public void renderButton(int mouseX, int mouseY, float partialTicks) {
            int a = MathHelper.ceil(this.alpha * 255.0F);
            boolean hovered = this.isHovered();

            int bg = hovered
                    ? ((a * 230 / 255) << 24 | ACCENT)
                    : ((a * 140 / 255) << 24 | 0x101522);

            fill(this.x, this.y, this.x + this.width, this.y + this.height, bg);

            // Icon (left side)
            int iconColor = (a << 24) | 0xFFFFFF;
            int iconX = this.x + 10;
            int iconY = this.y + (this.height - ICON_SIZE) / 2;
            this.glyph.draw(iconX, iconY, ICON_SIZE, iconColor);

            // Label
            int textX = this.x + this.width / 2 + 6;
            drawCenteredString(MainMenuScreen.this.font, this.getMessage(),
                    textX, this.y + (this.height - 8) / 2, (a << 24) | 0xFFFFFF);

            if (hovered) {
                Mouse.showCursor(EnumCursorType.HAND);
            }
        }
    }

    // ──────────────────────────────────────────────────────────────
    // Pure icon button (Discord top-right)
    // ──────────────────────────────────────────────────────────────
    private class IconOnlyButton extends Button {

        private final Glyph glyph;

        IconOnlyButton(int x, int y, Glyph glyph, Button.IPressable action) {
            super(x, y, 24, 24, "", action);
            this.glyph = glyph;
        }

        @Override
        public void renderButton(int mouseX, int mouseY, float partialTicks) {
            int a = MathHelper.ceil(this.alpha * 255.0F);
            boolean hovered = this.isHovered();

            int bg = hovered
                    ? ((a * 200 / 255) << 24 | ACCENT)
                    : ((a * 120 / 255) << 24 | 0x101522);

            fill(this.x, this.y, this.x + this.width, this.y + this.height, bg);

            int iconColor = (a << 24) | 0xFFFFFF;
            int iconX = this.x + (this.width - ICON_SIZE) / 2;
            int iconY = this.y + (this.height - ICON_SIZE) / 2;
            this.glyph.draw(iconX, iconY, ICON_SIZE, iconColor);

            if (hovered) {
                Mouse.showCursor(EnumCursorType.HAND);
            }
        }
    }
}