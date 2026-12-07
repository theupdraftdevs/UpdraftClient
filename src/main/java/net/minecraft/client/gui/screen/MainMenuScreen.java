package net.minecraft.client.gui.screen;

import com.google.common.collect.Lists;
import com.mojang.blaze3d.platform.GLX;
import com.mojang.blaze3d.platform.GlStateManager;
import net.eymenwsmc.java.CompletableFuture;
import net.eymenwsmc.gui.CreditsScreen;
import net.eymenwsmc.Util;
import net.eymenwsmc.gui.UpdateOverlay;
import net.eymenwsmc.network.NetworkHandler;
import net.eymenwsmc.socials.GuiSocialInfoScreen;
import net.eymenwsmc.socials.GuiSocialLoginScreen;
import net.lax1dude.eaglercraft.*;
import net.lax1dude.eaglercraft.internal.EnumCursorType;
import net.lax1dude.eaglercraft.profile.GuiScreenEditProfile;
import net.lax1dude.eaglercraft.profile.EaglerProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.AccessibilityScreen;
import net.minecraft.client.gui.widget.Widget;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.gui.widget.button.ImageButton;
import net.minecraft.client.renderer.RenderSkybox;
import net.minecraft.client.renderer.RenderSkyboxCube;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.resources.IResource;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SharedConstants;
import net.minecraft.util.StringUtils;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.storage.SaveFormat;
import net.minecraft.world.storage.WorldInfo;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.io.BufferedReader;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Executor;

@OnlyIn(Dist.CLIENT)
public class MainMenuScreen extends Screen {
    public static final RenderSkyboxCube PANORAMA_RESOURCES = new RenderSkyboxCube(new ResourceLocation("textures/gui/title/background/panorama"));
    private static final ResourceLocation PANORAMA_OVERLAY_TEXTURES = new ResourceLocation("textures/gui/title/background/panorama_overlay.png");
    private static final ResourceLocation ACCESSIBILITY_TEXTURES = new ResourceLocation("textures/gui/friends.png");
    private static final ResourceLocation ACCESSIBILITY_TEXTURES1 = new ResourceLocation("textures/gui/accessibility.png");
    private final boolean showTitleWronglySpelled;
    private static final ResourceLocation SPLASH_TEXTS = new ResourceLocation("texts/splashes.txt");
    private EaglercraftRandom random = new EaglercraftRandom();
    private String splashText;
    private Button buttonResetDemo;

    private MainMenuScreen.WarningDisplay openGLWarning1;
    private static final ResourceLocation MINECRAFT_TITLE_TEXTURES = new ResourceLocation("textures/gui/title/minecraft.png");
    private static final ResourceLocation MINECRAFT_TITLE_EDITION = new ResourceLocation("textures/gui/title/edition.png");
    private boolean hasCheckedForRealmsNotification;
    private int widthCopyright;
    private int widthCopyrightRest;
    private final boolean showFadeInAnimation;
    private long firstRenderTime;

    private boolean updateAvailable = false;
    private String updateDownloadUrl = null;
    private UpdateOverlay updateOverlay;
    private boolean updateCheckRequested = false;

    /* Left-hand menu column: the buttons live on the side of the screen so
     * the panorama stays readable, with the profile card on top. */
    private int menuX;
    private int menuWidth;
    private int menuTop;
    private int menuBottom;
    private int profileX;
    private int profileY;
    private int profileWidth;
    private int quickX;
    private int quickWidth;
    private static final int MENU_PANEL_HEIGHT = 188;
    private static final int PROFILE_HEIGHT = MENU_PANEL_HEIGHT;

    /** True when the mouse is over the full profile card. */
    private boolean isOverProfile(double mouseX, double mouseY) {
        return mouseX >= this.profileX && mouseX < this.profileX + this.profileWidth
                && mouseY >= this.profileY && mouseY < this.profileY + PROFILE_HEIGHT;
    }

    public MainMenuScreen() {
        this(false);
    }

    public MainMenuScreen(boolean fadeIn) {
        super(new TranslationTextComponent("narrator.screen.title"));
        this.showFadeInAnimation = fadeIn;
        this.showTitleWronglySpelled = (double) (new Random()).nextFloat() < 1.0E-4D;
        if (!GLX.supportsOpenGL2()) {
            this.openGLWarning1 = new MainMenuScreen.WarningDisplay((new TranslationTextComponent("title.oldgl.eol.line1")).applyTextStyle(TextFormatting.RED).applyTextStyle(TextFormatting.BOLD), (new TranslationTextComponent("title.oldgl.eol.line2")).applyTextStyle(TextFormatting.RED).applyTextStyle(TextFormatting.BOLD), "https://help.mojang.com/customer/portal/articles/325948?ref=game");
        }

    }

    public void tick() {
        NetworkHandler.tick();

        if (!updateCheckRequested) {
            if (NetworkHandler.isConnected()) {
                NetworkHandler.requestVersionCheck();
                updateCheckRequested = true;
            } else if (!NetworkHandler.isConnecting) {
                NetworkHandler.connect();
            }
        }

        if (NetworkHandler.versionCheckDone) {
            boolean hasUpdate = Util.checkForUpdates();
            updateAvailable = hasUpdate;
            updateDownloadUrl = NetworkHandler.latestDownloadUrl;
            if (this.updateOverlay != null) {
                this.updateOverlay.setUpdateAvailable(hasUpdate);
            }
        }
    }

    public static CompletableFuture<Void> loadAsync(TextureManager texMngr, Executor backgroundExecutor) {
        return CompletableFuture.allOf(texMngr.loadAsync(MINECRAFT_TITLE_TEXTURES, backgroundExecutor), texMngr.loadAsync(MINECRAFT_TITLE_EDITION, backgroundExecutor), texMngr.loadAsync(PANORAMA_OVERLAY_TEXTURES, backgroundExecutor), PANORAMA_RESOURCES.loadAsync(texMngr, backgroundExecutor));
    }

    public boolean isPauseScreen() {
        return false;
    }

    public boolean shouldCloseOnEsc() {
        return false;
    }

    protected void init() {
        this.splashText = "missingno";
        IResource iresource = null;

        try {
            List<String> list = Lists.<String>newArrayList();
            iresource = Minecraft.getInstance().getResourceManager().getResource(SPLASH_TEXTS);
            BufferedReader bufferedreader = new BufferedReader(
                    new InputStreamReader(iresource.getInputStream(), StandardCharsets.UTF_8));
            String s;
            while ((s = bufferedreader.readLine()) != null) {
                s = s.trim();
                if (!s.isEmpty()) {
                    list.add(s);
                }
            }
            if (!list.isEmpty()) {
                while (true) {
                    this.splashText = list.get(random.nextInt(list.size()));
                    if (this.splashText.hashCode() != 125780783) {
                        break;
                    }
                }
            }
        } catch (IOException ignored) {
        } finally {
            IOUtils.closeQuietly((Closeable) iresource);
        }

        this.widthCopyright = this.font.getStringWidth("Copyright Mojang AB. Do not distribute!");
        this.widthCopyrightRest = this.width - this.widthCopyright - 2;

        int totalWidth = 552;
        int left = Math.max(12, (this.width - totalWidth) / 2);
        this.profileX = left;
        this.profileWidth = 160;
        this.menuX = left + 176;
        this.menuWidth = 200;
        this.quickX = left + 392;
        this.quickWidth = 160;
        this.menuTop = Math.max(122, Math.min(this.height - MENU_PANEL_HEIGHT - 28, 132));
        this.menuBottom = this.menuTop + MENU_PANEL_HEIGHT;
        this.profileY = this.menuTop;

        if (this.width < totalWidth + 24) {
            // Keep the primary actions centered on compact windows. The side
            // cards become a compact top/bottom strip instead of overlapping.
            this.menuWidth = Math.min(220, this.width - 32);
            this.menuX = (this.width - this.menuWidth) / 2;
            this.profileX = this.menuX;
            this.profileWidth = this.menuWidth;
            this.quickX = this.menuX;
            this.quickWidth = this.menuWidth;
        }

        int buttonY = this.menuTop + 38;
        if (this.mc.isDemo()) {
            this.addDemoButtons(buttonY, 34);
            this.addButton(new MenuButton(this.menuX, buttonY + 68, this.menuWidth, 28,
                    I18n.format("menu.options"), MenuIcon.OPTIONS, button -> {
                this.mc.displayGuiScreen(new OptionsScreen(this, this.mc.gameSettings));
            }));
            this.addButton(new MenuButton(this.menuX, buttonY + 102, this.menuWidth, 28,
                    "Quit Game", MenuIcon.RESET, button -> this.mc.shutdown()));
        } else {
            this.addButton(new MenuButton(this.menuX, buttonY, this.menuWidth, 28,
                    I18n.format("menu.singleplayer"), MenuIcon.SINGLEPLAYER, button -> {
                this.mc.displayGuiScreen(new WorldSelectionScreen(this));
            }));
            this.addButton(new MenuButton(this.menuX, buttonY + 34, this.menuWidth, 28,
                    I18n.format("menu.multiplayer"), MenuIcon.MULTIPLAYER, button -> {
                this.mc.displayGuiScreen(new MultiplayerScreen(this));
            }));
            this.addButton(new MenuButton(this.menuX, buttonY + 68, this.menuWidth, 28,
                    I18n.format("menu.options"), MenuIcon.OPTIONS, button -> {
                this.mc.displayGuiScreen(new OptionsScreen(this, this.mc.gameSettings));
            }));
            this.addButton(new MenuButton(this.menuX, buttonY + 102, this.menuWidth, 28,
                    "Quit Game", MenuIcon.RESET, button -> this.mc.shutdown()));
        }

        if (this.width >= 576) {
            int quickY = this.menuTop + 36;
            this.addButton(new MenuButton(this.quickX, quickY, this.quickWidth, 24,
                    "Discord", MenuIcon.DISCORD, button -> this.joindiscord()));
            this.addButton(new MenuButton(this.quickX, quickY + 29, this.quickWidth, 24,
                    "Quick Join", MenuIcon.PLAY, button -> {
                this.mc.displayGuiScreen(new MultiplayerScreen(this));
            }));
            this.addButton(new MenuButton(this.quickX, quickY + 58, this.quickWidth, 24,
                    "Resource Packs", MenuIcon.PACKS, button -> {
                this.mc.displayGuiScreen(new ResourcePacksScreen(this));
            }));
            this.addButton(new MenuButton(this.quickX, quickY + 87, this.quickWidth, 24,
                    "Mods", MenuIcon.MODS, button -> {
                this.mc.displayGuiScreen(new ModsScreen(this));
            }));
            this.addButton(new MenuButton(this.profileX + 8, this.profileY + 145, this.profileWidth - 16, 26,
                    "Edit Skin / Cape", MenuIcon.PROFILE, button -> {
                this.mc.displayGuiScreen(new GuiScreenEditProfile(this));
            }));
        }

        if (this.openGLWarning1 != null) {
            this.openGLWarning1.init(buttonY);
        }
        if (this.updateOverlay == null) {
            this.updateOverlay = new UpdateOverlay();
        }
        this.addButton(this.updateOverlay.getDownloadButton());
        this.updateCheckRequested = false;
    }

    private void addSingleplayerMultiplayerButtons(int yIn, int rowHeightIn) {
        this.addButton(new MenuButton(this.menuX, yIn, this.menuWidth, 20, I18n.format("menu.singleplayer"), MenuIcon.SINGLEPLAYER, (p_213089_1_) -> {
            this.mc.displayGuiScreen(new WorldSelectionScreen(this));
        }));
        this.addButton(new MenuButton(this.menuX, yIn + rowHeightIn * 1, this.menuWidth, 20, I18n.format("menu.multiplayer"), MenuIcon.MULTIPLAYER, (p_213086_1_) -> {
            this.mc.displayGuiScreen(new MultiplayerScreen(this));
        }));
        this.addButton(new MenuButton(this.menuX, yIn + rowHeightIn * 2, this.menuWidth, 20, I18n.format("Join the Discord"), MenuIcon.DISCORD, (p_213095_1_) -> {
            this.joindiscord();
        }));
    }

    private void addDemoButtons(int yIn, int rowHeightIn) {
        this.addButton(new MenuButton(this.menuX, yIn, this.menuWidth, 20, I18n.format("menu.playdemo"), MenuIcon.PLAY, (p_213092_1_) -> {
            this.mc.launchIntegratedServer("Demo_World", "Demo_World", MinecraftServer.DEMO_WORLD_SETTINGS);
        }));
        this.buttonResetDemo = this.addButton(new MenuButton(this.menuX, yIn + rowHeightIn * 1, this.menuWidth, 20, I18n.format("menu.resetdemo"), MenuIcon.RESET, (p_213091_1_) -> {
            SaveFormat saveformat1 = this.mc.getSaveLoader();
            WorldInfo worldinfo1 = saveformat1.getWorldInfo("Demo_World");
            if (worldinfo1 != null) {
                this.mc.displayGuiScreen(new ConfirmScreen(this::deleteDemoWorld, new TranslationTextComponent("selectWorld.deleteQuestion"), new TranslationTextComponent("selectWorld.deleteWarning", worldinfo1.getWorldName()), I18n.format("selectWorld.deleteButton"), I18n.format("gui.cancel")));
            }

        }));
        SaveFormat saveformat = this.mc.getSaveLoader();
        WorldInfo worldinfo = saveformat.getWorldInfo("Demo_World");
        if (worldinfo == null) {
            this.buttonResetDemo.active = false;
        }

    }

    private void joindiscord() {
        EagRuntime.openLink("https://dsc.gg/updraft");
    }

    /**
     * Compact profile row: the player's head (with its hat overlay) and the
     * username next to it. Clicking anywhere on the row opens the full editor.
     */
    private void renderProfileCard(int mouseX, int mouseY, float alpha) {
        if (this.width < 576) {
            return;
        }
        int x = this.profileX;
        int y = this.profileY;
        boolean hovered = this.isOverProfile(mouseX, mouseY);
        this.drawCenteredString(this.font, "PLAYER PROFILE", x + this.profileWidth / 2, y + 13, 0xFFF0B429);

        int headSize = 42;
        int headX = x + (this.profileWidth - headSize) / 2;
        int headY = y + 31;
        renderGoldPanel(headX - 3, headY - 3, headSize + 6, headSize + 6, hovered);
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableBlend();
        this.mc.getTextureManager().bindTexture(EaglerProfile.getActiveSkinResourceLocation());
        blit(headX, headY, headSize, headSize, 8.0F, 8.0F, 8, 8, 64, 64);
        blit(headX, headY, headSize, headSize, 40.0F, 8.0F, 8, 8, 64, 64);

        this.drawCenteredString(this.font, EaglerProfile.getName(), x + this.profileWidth / 2, y + 84,
                hovered ? 0xFFFFFFFF : 0xFFE8E3D8);
        this.drawCenteredString(this.font, "• PROFILE READY", x + this.profileWidth / 2, y + 100, 0xFFB0B0B0);
        if (hovered) {
            Mouse.showCursor(EnumCursorType.HAND);
        }
    }

    private void renderGoldAtmosphere() {
        long time = net.minecraft.util.Util.milliTime();
        for (int i = 0; i < 26; ++i) {
            float phase = (time * 0.00035F) + i * 1.71F;
            int x = Math.floorMod(i * 83 + (int) (MathHelper.sin(phase) * 24.0F), Math.max(1, this.width));
            int y = Math.floorMod(i * 47 + (int) (MathHelper.cos(phase * 0.73F) * 18.0F), Math.max(1, this.height));
            int alpha = 28 + (int) ((MathHelper.sin(phase * 1.3F) + 1.0F) * 30.0F);
            int color = (alpha << 24) | 0x00F0B429;
            this.fill(x, y, x + (i % 5 == 0 ? 3 : 2), y + (i % 5 == 0 ? 3 : 2), color);
        }
    }

    private static void renderGoldPanel(int x, int y, int width, int height, boolean highlighted) {
        AbstractGui.fill(x - 2, y - 2, x + width + 2, y + height + 2, highlighted ? 0x22F0B429 : 0x0EC9921A);
        AbstractGui.fill(x, y, x + width, y + height, 0xE9080808);
        AbstractGui.fill(x, y, x + width, y + 1, 0xFFC9921A);
        AbstractGui.fill(x, y + height - 1, x + width, y + height, 0xFF7B5715);
        AbstractGui.fill(x, y, x + 1, y + height, 0xFFC9921A);
        AbstractGui.fill(x + width - 1, y, x + width, y + height, 0xFF7B5715);
    }

    private static void renderGoldButton(int x, int y, int width, int height, boolean hovered, boolean active, float alpha) {
        int a = MathHelper.ceil(alpha * 255.0F);
        int fill = !active ? 0xFF090909 : (hovered ? 0xFF211806 : 0xFF101010);
        int border = !active ? 0xFF4A3B20 : (hovered ? 0xFFF0B429 : 0xFF8A641B);
        if (active && hovered) {
            AbstractGui.fill(x - 3, y - 3, x + width + 3, y + height + 3, (Math.min(75, a / 3) << 24) | 0x00F0B429);
        }
        AbstractGui.fill(x, y, x + width, y + height, (a << 24) | (fill & 0xFFFFFF));
        AbstractGui.fill(x, y, x + width, y + 1, (a << 24) | (border & 0xFFFFFF));
        AbstractGui.fill(x, y + height - 1, x + width, y + height, (a << 24) | (border & 0xFFFFFF));
        AbstractGui.fill(x, y, x + 1, y + height, (a << 24) | (border & 0xFFFFFF));
        AbstractGui.fill(x + width - 1, y, x + width, y + height, (a << 24) | (border & 0xFFFFFF));
    }

    public void render(int p_render_1_, int p_render_2_, float p_render_3_) {
        GlStateManager.enableAlphaTest();
        GlStateManager.enableBlend();
        if (this.firstRenderTime == 0L && this.showFadeInAnimation) {
            this.firstRenderTime = net.minecraft.util.Util.milliTime();
        }

        float f = this.showFadeInAnimation ? (float) (net.minecraft.util.Util.milliTime() - this.firstRenderTime) / 1000.0F : 1.0F;
        fill(0, 0, this.width, this.height, 0xFF000000);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        this.renderGoldAtmosphere();
        int i = 274;
        int j = this.width / 2 - 137;
        int k = 30;
        this.mc.getTextureManager().bindTexture(PANORAMA_OVERLAY_TEXTURES);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, this.showFadeInAnimation ? (float) MathHelper.ceil(MathHelper.clamp(f, 0.0F, 1.0F)) : 1.0F);
        blit(0, 0, this.width, this.height, 0.0F, 0.0F, 16, 128, 16, 128);
        float f1 = this.showFadeInAnimation ? MathHelper.clamp(f - 1.0F, 0.0F, 1.0F) : 1.0F;
        int l = MathHelper.ceil(f1 * 255.0F) << 24;
        if ((l & -67108864) != 0) {
            GlStateManager.color4f(1.0F, 1.0F, 1.0F, f1);

            int titleCenter = this.width / 2;
            float bob = MathHelper.sin((float) (net.minecraft.util.Util.milliTime() % 4000L) / 4000.0F * ((float) Math.PI * 2.0F)) * 2.0F;
            int logoTop = 12 + (int) bob;
            int glowAlpha = 16 + (int) ((MathHelper.sin((float) (net.minecraft.util.Util.milliTime() % 2600L) / 2600.0F * ((float) Math.PI * 2.0F)) + 1.0F) * 9.0F);
            fill(titleCenter - 120, logoTop - 5, titleCenter + 120, logoTop + 82, (glowAlpha << 24) | 0x00F0B429);
            GlStateManager.pushMatrix();
            GlStateManager.translatef((float) titleCenter, (float) logoTop, 0.0F);
            float titleScale = Math.min(1.0F, (this.width - 36) / (float) Math.max(1, net.minecraft.client.gui.TitleLogo.logoWidth()));
            GlStateManager.scalef(titleScale, titleScale, 1.0F);
            GlStateManager.color4f(1.0F, 0.78F, 0.28F, f1);
            net.minecraft.client.gui.TitleLogo.drawLockup(0, 0);
            GlStateManager.popMatrix();

            this.drawCenteredString(this.font, "UPDRAFT CLIENT  •  " + EaglercraftVersion.projectForkVersion,
                    titleCenter, 91, 0x00F0B429 | l);
            if (this.splashText != null) {
                float splashPulse = 1.0F + MathHelper.sin((float) (net.minecraft.util.Util.milliTime() % 1800L) / 1800.0F * ((float) Math.PI * 2.0F)) * 0.025F;
                GlStateManager.pushMatrix();
                GlStateManager.translatef((float) titleCenter, 108.0F, 0.0F);
                GlStateManager.scalef(splashPulse, splashPulse, 1.0F);
                this.drawCenteredString(this.font, this.splashText, 0, 0, 0x00B0B0B0 | l);
                GlStateManager.popMatrix();
            }

            String s = "Updraft Client" + "BETA";
            String s1 = EaglercraftVersion.projectForkName + " (" + EaglercraftVersion.projectForkVersion + ")";
            if (this.mc.isDemo()) {
                s = s + " Demo";
            } else {
                s = s + ("release".equalsIgnoreCase(this.mc.getVersionType()) ? "" : "/" + this.mc.getVersionType());
            }

            String lbl = "CREDITS.txt";
            int w = font.getStringWidth(lbl) * 3 / 4;

            int startX = this.width - w - 4;
            int endX = this.width;
            int startY = 0;
            int endY = 10;
            boolean isHovered = p_render_1_ >= startX && p_render_1_ <= endX && p_render_2_ >= startY && p_render_2_ <= endY;

            if (isHovered) {
                Mouse.showCursor(EnumCursorType.HAND);
                fill(startX, startY, endX, endY, 0x55000099);
            } else {
                fill(startX, startY, endX, endY, 0x55200000);
            }
            GlStateManager.pushMatrix();
            GlStateManager.translated((this.width - w - 2), 2.0f, 0.0f);
            GlStateManager.scalef(0.75f, 0.75f, 0.75f);
            drawString(font, lbl, 0, 0, 16777215);
            GlStateManager.popMatrix();

            this.drawString(this.font, s1, 2, this.height - 10, 16777215 | l);
            this.drawString(this.font, s, 2, this.height - 20, 16777215 | l);
            this.drawString(this.font, "Presented by UpdraftStudios", this.widthCopyrightRest, this.height - 10, 16777215 | l);
            if (p_render_1_ > this.widthCopyrightRest && p_render_1_ < this.widthCopyrightRest + this.widthCopyright && p_render_2_ > this.height - 10 && p_render_2_ < this.height) {
                fill(this.widthCopyrightRest, this.height - 1, this.widthCopyrightRest + this.widthCopyright, this.height, 16777215 | l);
            }

            boolean wideLayout = this.width >= 576;
            renderGoldPanel(this.menuX - 10, this.menuTop - 8, this.menuWidth + 20,
                    (this.menuBottom - this.menuTop) + 16, false);
            if (wideLayout) {
                renderGoldPanel(this.profileX - 8, this.profileY - 8, this.profileWidth + 16,
                        PROFILE_HEIGHT + 16, this.isOverProfile(p_render_1_, p_render_2_));
                renderGoldPanel(this.quickX - 8, this.menuTop - 8, this.quickWidth + 16,
                        PROFILE_HEIGHT + 16, false);
                this.drawCenteredString(this.font, "QUICK ACCESS", this.quickX + this.quickWidth / 2,
                        this.menuTop + 14, 0xFFF0B429);
            }
            this.drawCenteredString(this.font, "PLAY", this.menuX + this.menuWidth / 2,
                    this.menuTop + 17, 0xFFF0B429);
            this.renderProfileCard(p_render_1_, p_render_2_, f1);

            // A thin animated gold rule anchors the footer without competing
            // with the three-column menu.
            int lineWidth = Math.max(80, this.width / 3);
            int lineX = (this.width - lineWidth) / 2;
            int shimmer = (int) (net.minecraft.util.Util.milliTime() % Math.max(1, lineWidth));
            fill(lineX, this.height - 24, lineX + lineWidth, this.height - 23, 0xFF493510);
            fill(lineX + shimmer, this.height - 25, Math.min(lineX + lineWidth, lineX + shimmer + 24),
                    this.height - 22, 0xFFF0B429);

            if (this.openGLWarning1 != null) {
                this.openGLWarning1.render(l);
            }

            for (Widget widget : this.buttons) {
                widget.setAlpha(f1);
            }

            if (this.updateOverlay != null) {
                this.updateOverlay.render(p_render_1_, p_render_2_, p_render_3_);
            }

            super.render(p_render_1_, p_render_2_, p_render_3_);

        }
    }

    public boolean mouseClicked(double p_mouseClicked_1_, double p_mouseClicked_3_, int p_mouseClicked_5_) {
        String lbl = "CREDITS.txt";
        int w = font.getStringWidth(lbl) * 3 / 4;
        if (p_mouseClicked_1_ >= (this.width - w - 4) && p_mouseClicked_1_ <= this.width && p_mouseClicked_3_ >= 0 && p_mouseClicked_3_ <= 10) {
            String resStr = EagRuntime.getResourceString("/assets/eagler/CREDITS.txt");
            if (resStr != null) {
                this.mc.displayGuiScreen(new CreditsScreen());
            }
        }
        if (p_mouseClicked_5_ == 0 && this.width >= 576 && this.isOverProfile(p_mouseClicked_1_, p_mouseClicked_3_)) {
            net.minecraft.client.mod.ModSounds.click(this.mc);
            this.mc.displayGuiScreen(new GuiScreenEditProfile(this));
            return true;
        }
        if (super.mouseClicked(p_mouseClicked_1_, p_mouseClicked_3_, p_mouseClicked_5_)) {
            return true;
        } else if (this.openGLWarning1 != null && this.openGLWarning1.mouseClicked(p_mouseClicked_1_, p_mouseClicked_3_)) {
            return true;
        } else {
            if (p_mouseClicked_1_ > (double) this.widthCopyrightRest && p_mouseClicked_1_ < (double) (this.widthCopyrightRest + this.widthCopyright) && p_mouseClicked_3_ > (double) (this.height - 10) && p_mouseClicked_3_ < (double) this.height) {
            }

            return false;
        }

    }

    public void removed() {

    }

    private void deleteDemoWorld(boolean p_213087_1_) {
        if (p_213087_1_) {
            SaveFormat saveformat = this.mc.getSaveLoader();
            saveformat.deleteWorldDirectory("Demo_World");
        }

        this.mc.displayGuiScreen(this);
    }

    /**
     * Tiny 8x8 pixel-art glyphs drawn next to the main menu button labels so
     * every action has a recognisable icon without needing extra textures.
     */
    enum MenuIcon {
        SINGLEPLAYER(
                "...##...",
                "..####..",
                ".######.",
                "##.##.##",
                "...##...",
                "...##...",
                "...##...",
                "........"),
        MULTIPLAYER(
                "..####..",
                ".#....#.",
                "#..##..#",
                "#.####.#",
                "#.####.#",
                "#..##..#",
                ".#....#.",
                "..####.."),
        DISCORD(
                ".######.",
                "#......#",
                "#.####.#",
                "#.#..#.#",
                "#.####.#",
                "#......#",
                ".######.",
                "...##..."),
        OPTIONS(
                "..#..#..",
                "..####..",
                ".######.",
                "###..###",
                "###..###",
                ".######.",
                "..####..",
                "..#..#.."),
        PLAY(
                ".##.....",
                ".####...",
                ".#####..",
                ".######.",
                ".######.",
                ".#####..",
                ".####...",
                ".##....."),
        PROFILE(
                "..####..", ".######.", "##.####.#", "##.####.#", ".######.", "..####..", "...##...", "........"),
        PACKS(
                "########", "#......#", "#.####.#", "#.#..#.#", "#.####.#", "#......#", "########", "...##..."),
        MODS(
                "..####..", ".##..##.", "##.##.##", "##.##.##", ".##..##.", "..####..", "...##...", "........"),
        RESET(
                "##....##",
                ".##..##.",
                "..####..",
                "...##...",
                "...##...",
                "..####..",
                ".##..##.",
                "##....##");

        private final String[] rows;

        MenuIcon(String... rows) {
            this.rows = rows;
        }

        void draw(int x, int y, int color) {
            for (int row = 0; row < this.rows.length; row++) {
                String line = this.rows[row];
                for (int col = 0; col < line.length(); col++) {
                    if (line.charAt(col) == '#') {
                        AbstractGui.fill(x + col, y + row, x + col + 1, y + row + 1, color);
                    }
                }
            }
        }
    }

    /** Button that keeps the theme styling but adds a small icon on the left. */
    static class MenuButton extends Button {
        private final MenuIcon icon;

        MenuButton(int x, int y, int width, int height, String text, MenuIcon icon, Button.IPressable onPress) {
            super(x, y, width, height, text, onPress);
            this.icon = icon;
        }

        @Override
        public void renderButton(int mouseX, int mouseY, float partialTicks) {
            Minecraft minecraft = Minecraft.getInstance();
            GlStateManager.disableDepthTest();
            renderGoldButton(this.x, this.y, this.width, this.height,
                    this.isHovered(), this.active, this.alpha);
            this.renderBg(minecraft, mouseX, mouseY);
            int textColor = net.minecraft.client.gui.theme.ClientTheme.buttonTextColor(this.isHovered(), this.active);
            int alpha = MathHelper.ceil(this.alpha * 255.0F) << 24;
            int argb = (textColor & 0xFFFFFF) | alpha;
            if (this.icon != null) {
                this.icon.draw(this.x + 6, this.y + (this.height - 8) / 2, argb);
            }
            this.drawCenteredString(minecraft.fontRenderer, this.getMessage(),
                    this.x + this.width / 2, this.y + (this.height - 8) / 2, argb);
        }
    }

    @OnlyIn(Dist.CLIENT)
    class WarningDisplay {
        private int secondLineWidth;
        private int left;
        private int top;
        private int right;
        private int bottom;
        private final ITextComponent firstLine;
        private final ITextComponent secondLine;
        private final String onClickURL;

        public WarningDisplay(ITextComponent line1, ITextComponent line2, String url) {
            this.firstLine = line1;
            this.secondLine = line2;
            this.onClickURL = url;
        }

        public void init(int yIn) {
            int i = MainMenuScreen.this.font.getStringWidth(this.firstLine.getString());
            this.secondLineWidth = MainMenuScreen.this.font.getStringWidth(this.secondLine.getString());
            int j = Math.max(i, this.secondLineWidth);
            this.left = (MainMenuScreen.this.width - j) / 2;
            this.top = yIn - 24;
            this.right = this.left + j;
            this.bottom = this.top + 24;
        }

        public void render(int alpha) {
            AbstractGui.fill(this.left - 2, this.top - 2, this.right + 2, this.bottom - 1, 1428160512);
            MainMenuScreen.this.drawString(MainMenuScreen.this.font, this.firstLine.getFormattedText(), this.left, this.top, 16777215 | alpha);
            MainMenuScreen.this.drawString(MainMenuScreen.this.font, this.secondLine.getFormattedText(), (MainMenuScreen.this.width - this.secondLineWidth) / 2, this.top + 12, 16777215 | alpha);
        }

        public boolean mouseClicked(double mouseX, double p_223418_3_) {
            if (!StringUtils.isNullOrEmpty(this.onClickURL) && mouseX >= (double) this.left && mouseX <= (double) this.right && p_223418_3_ >= (double) this.top && p_223418_3_ <= (double) this.bottom) {
                MainMenuScreen.this.mc.displayGuiScreen(new ConfirmOpenLinkScreen((p_223421_1_) -> {
                    if (p_223421_1_) {
                        net.minecraft.util.Util.getOSType().openURI(this.onClickURL);
                    }

                    MainMenuScreen.this.mc.displayGuiScreen(MainMenuScreen.this);
                }, this.onClickURL, true));
                return true;
            } else {
                return false;
            }
        }
    }
}
