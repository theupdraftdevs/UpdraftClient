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
import net.minecraft.client.gui.theme.LoadingBackground;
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

    // ---------------------------------------------------------------------
    // Settings. Everything you're likely to want to change is here.
    // ---------------------------------------------------------------------

    /** Link cards in the top-left. Leave WEBSITE_URL empty ("") to hide the website card. */
    private static final String DISCORD_URL = "https://dsc.gg/updraft";
    private static final String DISCORD_TEXT = "dsc.gg/updraft";
    private static final String WEBSITE_URL = "";
    private static final String WEBSITE_TEXT = "";

    /**
     * Background. For the blurred look: blur your image in an image editor, put it at the
     * CUSTOM_BACKGROUND path, set its size below, and turn USE_CUSTOM_BACKGROUND on.
     * Otherwise the panorama is used (it can't be blurred or shifted from here).
     */
    private static final boolean USE_CUSTOM_BACKGROUND = false;
    private static final ResourceLocation CUSTOM_BACKGROUND = new ResourceLocation("textures/gui/title/background/custom.png");
    private static final int BG_W = 1920;
    private static final int BG_H = 1080;
    private static final boolean USE_PANORAMA = true;

    /** Whole-screen parallax in pixels. 0 turns it off. */
    private static final float UI_PARALLAX = 5.0F;
    private static final float BACKGROUND_PARALLAX_X = 18.0F;
    private static final float BACKGROUND_PARALLAX_Y = 12.0F;

    /** Extras. All off or low by default for a clean look. */
    private static final int PARTICLE_COUNT = 24;
    private static final boolean MOUSE_SPOTLIGHT = false;
    private static final boolean EDGE_VIGNETTE = false;

    /** Logo image (your replaced minecraft.png): set to its real pixel size. */
    private static final ResourceLocation MINECRAFT_TITLE_TEXTURES = new ResourceLocation("textures/gui/title/minecraft.png");
    private static final int LOGO_W = 256;
    private static final int LOGO_H = 64;

    /** Rotating splash lines shown above the logo. */
    private static final String[] SPLASHES = new String[] {
            "Now with mods!",
            "Powered by Updraft!",
            "100% more updraft!",
            "Made by Updraft Studios!",
            "Say hi on Discord!",
            "Fabric, but in your browser!",
            "Zero installs required!",
            "Runs on a Chromebook!",
            "Pixels included!",
            "Now in 3D!",
            "Awesomely aerodynamic!",
            "Contains 0% lava!",
            "Ender pearls not included!",
            "Ask your doctor about Updraft!",
            "Ceci n'est pas un client!",
            "Also try the Nether!",
            "Safe for creepers!",
            "Built different!"
    };
    private final String splashText;

    // ---------------------------------------------------------------------

    public static final RenderSkyboxCube PANORAMA_RESOURCES = new RenderSkyboxCube(new ResourceLocation("textures/gui/title/background/panorama"));
    private static final ResourceLocation ACCESSIBILITY_TEXTURES = new ResourceLocation("textures/gui/friends.png");
    private static final ResourceLocation ACCESSIBILITY_TEXTURES1 = new ResourceLocation("textures/gui/accessibility.png");
    private static final ResourceLocation MINECRAFT_TITLE_EDITION = new ResourceLocation("textures/gui/title/edition.png");
    private final boolean showTitleWronglySpelled;
    private Button buttonResetDemo;

    private final RenderSkybox panorama = new RenderSkybox(PANORAMA_RESOURCES);

    private MainMenuScreen.WarningDisplay openGLWarning1;
    private boolean hasCheckedForRealmsNotification;
    private final boolean showFadeInAnimation;
    private long firstRenderTime;

    private boolean updateAvailable = false;
    private String updateDownloadUrl = null;
    private UpdateOverlay updateOverlay;
    private boolean updateCheckRequested = false;

    // Layout ---------------------------------------------------------------

    private static final int BTN_H = 22;
    private static final int BTN_GAP = 6;
    private static final int LOGO_BOX_H = 46;
    private static final int CARD_W = 124;
    private static final int CARD_H = 24;
    private static final int MIN_WIDTH_FOR_CORNERS = 380;

    private int btnW;
    private int groupTop;
    private int stackTop;

    // Animation state ------------------------------------------------------

    private final long animStart = net.minecraft.util.Util.milliTime();
    /** Set when the first button is drawn; the staggered entrance is measured from here. 0 = not started. */
    private static long entranceStart = 0L;
    private float parX = 0.0F;
    private float parY = 0.0F;
    /** Pixels the whole UI layer is shifted this frame. Mouse input is corrected by this. */
    private int uiShiftX = 0;
    private int uiShiftY = 0;
    private float spotX = -1.0F;
    private float spotY = -1.0F;

    // Server status pill ---------------------------------------------------
    // Hidden until your ping code calls setServerStatus(...) or setServerOffline().

    private static int serverState = 0; // 0 = unknown (hidden), 1 = online, 2 = offline
    private static int serverOnline = 0;
    private static int serverMax = 0;
    private static int serverPing = -1;

    /** Call this from your server ping code when you get a response. */
    public static void setServerStatus(int online, int max, int pingMs) {
        serverState = 1;
        serverOnline = Math.max(0, online);
        serverMax = Math.max(0, max);
        serverPing = pingMs;
    }

    /** Call this when the ping fails or times out. */
    public static void setServerOffline() {
        serverState = 2;
    }

    private int serverPillY() {
        return 8 + (WEBSITE_URL.isEmpty() ? 1 : 2) * (CARD_H + 4);
    }

    private boolean isOverServerPill(double mouseX, double mouseY) {
        if (this.width < MIN_WIDTH_FOR_CORNERS || serverState == 0) {
            return false;
        }
        int y = this.serverPillY();
        return mouseX >= 8 && mouseX < 8 + CARD_W && mouseY >= y && mouseY < y + 14;
    }

    private boolean isOverCredits(double mouseX, double mouseY) {
        int w = this.font.getStringWidth("CREDITS.txt") * 3 / 4;
        return mouseX >= this.width - w - 6 && mouseX <= this.width && mouseY >= this.height - 10 && mouseY <= this.height;
    }

    public MainMenuScreen() {
        this(false);
    }

    public MainMenuScreen(boolean fadeIn) {
        super(new TranslationTextComponent("narrator.screen.title"));
        this.showFadeInAnimation = fadeIn;
        this.showTitleWronglySpelled = (double) (new Random()).nextFloat() < 1.0E-4D;
        Random splashRandom = new Random();
        this.splashText = SPLASHES[splashRandom.nextInt(SPLASHES.length)];
        entranceStart = 0L;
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
        return CompletableFuture.allOf(texMngr.loadAsync(MINECRAFT_TITLE_TEXTURES, backgroundExecutor), texMngr.loadAsync(MINECRAFT_TITLE_EDITION, backgroundExecutor), PANORAMA_RESOURCES.loadAsync(texMngr, backgroundExecutor));
    }

    public boolean isPauseScreen() {
        return false;
    }

    public boolean shouldCloseOnEsc() {
        return false;
    }

    protected void init() {
        // Centered stack: logo on top, four buttons below.
        this.btnW = Math.max(130, Math.min(200, this.width / 4 + 30));
        int groupH = LOGO_BOX_H + 8 + 4 * BTN_H + 3 * BTN_GAP;
        this.groupTop = Math.max(36, (this.height - groupH) / 2 - 6);
        this.stackTop = this.groupTop + LOGO_BOX_H + 8;
        int bx = (this.width - this.btnW) / 2;
        int step = BTN_H + BTN_GAP;

        if (this.mc.isDemo()) {
            this.addButton(new MenuButton(bx, this.stackTop, this.btnW, BTN_H, I18n.format("menu.playdemo"), MenuIcon.PLAY, button -> {
                this.mc.launchIntegratedServer("Demo_World", "Demo_World", MinecraftServer.DEMO_WORLD_SETTINGS);
            }).enter(0, 0, 10));
            this.buttonResetDemo = this.addButton(new MenuButton(bx, this.stackTop + step, this.btnW, BTN_H, I18n.format("menu.resetdemo"), MenuIcon.TRASH, button -> {
                SaveFormat saveformat1 = this.mc.getSaveLoader();
                WorldInfo worldinfo1 = saveformat1.getWorldInfo("Demo_World");
                if (worldinfo1 != null) {
                    this.mc.displayGuiScreen(new ConfirmScreen(this::deleteDemoWorld, new TranslationTextComponent("selectWorld.deleteQuestion"), new TranslationTextComponent("selectWorld.deleteWarning", worldinfo1.getWorldName()), I18n.format("selectWorld.deleteButton"), I18n.format("gui.cancel")));
                }
            }).enter(1, 0, 10));
            SaveFormat saveformat = this.mc.getSaveLoader();
            if (saveformat.getWorldInfo("Demo_World") == null) {
                this.buttonResetDemo.active = false;
            }
        } else {
            this.addButton(new MenuButton(bx, this.stackTop, this.btnW, BTN_H,
                    I18n.format("menu.singleplayer"), MenuIcon.SINGLEPLAYER, button -> {
                this.mc.displayGuiScreen(new WorldSelectionScreen(this));
            }).enter(0, 0, 10));
            this.addButton(new MenuButton(bx, this.stackTop + step, this.btnW, BTN_H,
                    I18n.format("menu.multiplayer"), MenuIcon.MULTIPLAYER, button -> {
                this.mc.displayGuiScreen(new MultiplayerScreen(this));
            }).enter(1, 0, 10));
        }
        this.addButton(new MenuButton(bx, this.stackTop + step * 2, this.btnW, BTN_H,
                "Mods", MenuIcon.MODS, button -> {
            this.mc.displayGuiScreen(new ModsScreen(this));
        }).enter(2, 0, 10));
        this.addButton(new MenuButton(bx, this.stackTop + step * 3, this.btnW, BTN_H,
                I18n.format("menu.options"), MenuIcon.OPTIONS, button -> {
            this.mc.displayGuiScreen(new OptionsScreen(this, this.mc.gameSettings));
        }).enter(3, 0, 10));

        if (this.width >= MIN_WIDTH_FOR_CORNERS) {
            // Top-left link cards.
            this.addButton(new LinkCard(8, 8, CARD_W, CARD_H, "Join our Discord", DISCORD_TEXT, MenuIcon.DISCORD,
                    button -> this.joindiscord()).enter(4, -14, 0));
            if (!WEBSITE_URL.isEmpty()) {
                this.addButton(new LinkCard(8, 8 + CARD_H + 4, CARD_W, CARD_H, "Our website", WEBSITE_TEXT, MenuIcon.HOME,
                        button -> EagRuntime.openLink(WEBSITE_URL)).enter(5, -14, 0));
            }

            // Top-right: profile chip and a quit button.
            int quitX = this.width - 8 - CARD_H;
            this.addButton(new IconButton(quitX, 8, CARD_H, CARD_H, MenuIcon.QUIT,
                    button -> this.mc.shutdown()).enter(4, 14, 0));
            int chipW = 96;
            this.addButton(new ProfileChip(quitX - 4 - chipW, 8, chipW, CARD_H,
                    button -> this.mc.displayGuiScreen(new GuiScreenEditProfile(this))).enter(5, 14, 0));
        }

        if (this.openGLWarning1 != null) {
            this.openGLWarning1.init(this.stackTop);
        }
        if (this.updateOverlay == null) {
            this.updateOverlay = new UpdateOverlay();
        }
        this.addButton(this.updateOverlay.getDownloadButton());
        this.updateCheckRequested = false;
    }

    private void joindiscord() {
        EagRuntime.openLink(DISCORD_URL);
    }

    // ---------------------------------------------------------------------
    // Drawing helpers
    // ---------------------------------------------------------------------

    /** Blends two 0xRRGGBB colors. t = 0 gives from, t = 1 gives to. */
    private static int lerpColor(int from, int to, float t) {
        int r = (int) (((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * t);
        int g = (int) (((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * t);
        int b = (int) ((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
        return (r << 16) | (g << 8) | b;
    }

    /** 0xRRGGBB plus a 0..1 alpha, as an ARGB int. Alpha stays at 8 or above so the font renderer doesn't treat it as opaque. */
    private static int withAlpha(int rgb, float alpha) {
        int a = MathHelper.clamp((int) (alpha * 255.0F), 8, 255);
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    /** Filled rectangle with 2px stepped corners. Strips don't overlap, so translucent colors stay even. */
    private static void fillRounded(int x, int y, int w, int h, int color) {
        AbstractGui.fill(x + 2, y, x + w - 2, y + 1, color);
        AbstractGui.fill(x + 1, y + 1, x + w - 1, y + 2, color);
        AbstractGui.fill(x, y + 2, x + w, y + h - 2, color);
        AbstractGui.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, color);
        AbstractGui.fill(x + 2, y + h - 1, x + w - 2, y + h, color);
    }

    /** 1px outline that follows the stepped corners of fillRounded. */
    private static void outlineRounded(int x, int y, int w, int h, int topLeft, int bottomRight) {
        AbstractGui.fill(x + 2, y, x + w - 2, y + 1, topLeft);
        AbstractGui.fill(x + 1, y + 1, x + 2, y + 2, topLeft);
        AbstractGui.fill(x, y + 2, x + 1, y + h - 2, topLeft);
        AbstractGui.fill(x + w - 2, y + 1, x + w - 1, y + 2, bottomRight);
        AbstractGui.fill(x + w - 1, y + 2, x + w, y + h - 2, bottomRight);
        AbstractGui.fill(x + 1, y + h - 2, x + 2, y + h - 1, bottomRight);
        AbstractGui.fill(x + 2, y + h - 1, x + w - 2, y + h, bottomRight);
    }

    /** Soft elliptical glow: stacked ellipses that get smaller toward the center, so it is brightest in the middle. */
    private static void renderSoftGlow(int cx, int cy, int rx, int ry, int rgb, int peakAlpha, int rowStep) {
        final int layers = 6;
        int a = Math.max(1, peakAlpha / layers);
        int color = (a << 24) | (rgb & 0xFFFFFF);
        for (int layer = 0; layer < layers; layer++) {
            float s = 1.0F - layer / (float) layers;
            int lrx = (int) (rx * s);
            int lry = (int) (ry * s);
            if (lry < rowStep) {
                continue;
            }
            for (int dy = -lry; dy < lry; dy += rowStep) {
                float t = dy / (float) lry;
                int hw = (int) (lrx * MathHelper.sqrt(Math.max(0.0F, 1.0F - t * t)));
                if (hw > 0) {
                    AbstractGui.fill(cx - hw, cy + dy, cx + hw, cy + dy + rowStep, color);
                }
            }
        }
    }

    /**
     * Dark pill used by every button. hover is a 0..1 blend: the border lights up to the accent color,
     * a soft glow appears, and an accent line grows out from the center along the bottom edge.
     */
    private static void renderPill(int x, int y, int w, int h, float hover, boolean active, float alpha) {
        int a = MathHelper.ceil(alpha * 255.0F);
        int fill = !active ? 0x0A0F0D : lerpColor(0x0E1412, 0x1B2723, hover);
        int border = !active ? 0x1C2622 : lerpColor(0x26332E, 0x8FCBB6, hover);
        if (active && hover > 0.01F) {
            int glow = (int) (Math.min(60, a / 4) * hover);
            fillRounded(x - 2, y - 2, w + 4, h + 4, (glow << 24) | 0x008FCBB6);
        }
        fillRounded(x, y, w, h, (Math.min(a, 0xEA) << 24) | fill);
        outlineRounded(x, y, w, h, (a << 24) | border, (a << 24) | border);
        if (active && hover > 0.01F) {
            int lineW = (int) ((w - 8) * hover);
            int lineX = x + (w - lineW) / 2;
            AbstractGui.fill(lineX, y + h - 2, lineX + lineW, y + h - 1, (((int) (a * hover)) << 24) | 0x8FCBB6);
        }
    }

    // ---------------------------------------------------------------------
    // Background layers
    // ---------------------------------------------------------------------

    /** Flat background image, slightly oversized so it can slide with the mouse without showing edges. */
    private void renderCustomBackground(float fade) {
        float scale = Math.max(this.width / (float) BG_W, this.height / (float) BG_H) * 1.10F;
        int drawW = Math.max(1, (int) (BG_W * scale));
        int drawH = Math.max(1, (int) (BG_H * scale));
        int drawX = (this.width - drawW) / 2 + (int) (-this.parX * BACKGROUND_PARALLAX_X);
        int drawY = (this.height - drawH) / 2 + (int) (-this.parY * BACKGROUND_PARALLAX_Y);
        this.mc.getTextureManager().bindTexture(CUSTOM_BACKGROUND);
        GlStateManager.enableBlend();
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, fade);
        blit(drawX, drawY, drawW, drawH, 0.0F, 0.0F, BG_W, BG_H, BG_W, BG_H);
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** Darkens the screen edges so the eye lands on the middle. */
    private void renderVignette(float fade) {
        final int steps = 10;
        final int size = 6;
        for (int s = 0; s < steps; s++) {
            float k = 1.0F - s / (float) steps;
            int a = (int) (90.0F * k * k * fade);
            if (a <= 0) {
                continue;
            }
            int color = (a << 24) | 0x020504;
            int off = s * size;
            fill(off, 0, off + size, this.height, color);
            fill(this.width - off - size, 0, this.width - off, this.height, color);
            fill(0, off, this.width, off + size, color);
            fill(0, this.height - off - size, this.width, this.height - off, color);
        }
    }

    /**
     * Mint motes that drift upward and sway, like warm air rising. Nearer motes are bigger,
     * brighter and faster, and shift against the mouse for a little parallax. Everything is
     * computed from the clock, so there is no per-particle state.
     */
    private void renderUpdraft(int mouseX, int mouseY, float fade) {
        if (PARTICLE_COUNT <= 0) {
            return;
        }
        double time = (double) (net.minecraft.util.Util.milliTime() - this.animStart);
        float px = (mouseX - this.width * 0.5F) / Math.max(1, this.width);
        float py = (mouseY - this.height * 0.5F) / Math.max(1, this.height);
        double travel = this.height + 40.0D;

        for (int i = 0; i < PARTICLE_COUNT; ++i) {
            int h = i * 374761393 + 668265263;
            h = (h ^ (h >>> 13)) * 1274126177;
            h ^= h >>> 16;
            float r1 = (h & 0xFF) / 255.0F;
            float r2 = ((h >>> 8) & 0xFF) / 255.0F;
            float r3 = ((h >>> 16) & 0xFF) / 255.0F;

            float depth = 0.35F + r3 * 0.65F;
            double speed = 0.012D + 0.030D * depth;
            double t = (time * speed + r2 * travel) % travel;
            float life = (float) (t / travel);
            float envelope = MathHelper.sin(life * (float) Math.PI);

            float sway = (float) Math.sin(time * 0.0007D * (0.6D + r1) + i) * (6.0F + 10.0F * depth);
            int x = (int) (r1 * this.width + sway - px * 40.0F * depth);
            int y = (int) (this.height + 20.0D - t) - (int) (py * 20.0F * depth);

            int a = (int) (envelope * (40.0F + 90.0F * depth) * fade);
            if (a <= 2) {
                continue;
            }
            int rgb = (i % 3 == 0) ? 0xB8E8D8 : ((i % 3 == 1) ? 0x8FCBB6 : 0x6B9C88);
            int size = depth > 0.7F ? 2 : 1;
            if (depth > 0.6F) {
                fill(x - 1, y - 1, x + size + 1, y + size + 1, ((a / 4) << 24) | rgb);
            }
            fill(x, y, x + size, y + size, (a << 24) | rgb);
        }
    }

    /** A faint light that eases toward the mouse. */
    private void renderSpotlight(int mouseX, int mouseY, float fade) {
        if (!MOUSE_SPOTLIGHT) {
            return;
        }
        if (this.spotX < 0.0F) {
            this.spotX = mouseX;
            this.spotY = mouseY;
        }
        this.spotX += (mouseX - this.spotX) * 0.12F;
        this.spotY += (mouseY - this.spotY) * 0.12F;
        renderSoftGlow((int) this.spotX, (int) this.spotY, 90, 90, 0x8FCBB6, (int) (20.0F * fade), 4);
    }

    // ---------------------------------------------------------------------
    // Foreground pieces
    // ---------------------------------------------------------------------

    private void renderLogo(float f1) {
        int cx = this.width / 2;
        float bob = MathHelper.sin((float) ((net.minecraft.util.Util.milliTime() - this.animStart) % 4000L) / 4000.0F * ((float) Math.PI * 2.0F)) * 2.0F;
        int boxTop = this.groupTop + (int) bob;

        // Soft pulsing glow behind the logo.
        float glowPulse = (MathHelper.sin((float) ((net.minecraft.util.Util.milliTime() - this.animStart) % 2600L) / 2600.0F * ((float) Math.PI * 2.0F)) + 1.0F) * 0.5F;
        renderSoftGlow(cx, boxTop + LOGO_BOX_H / 2, this.btnW / 2 + 60, 38, 0x8FCBB6, (int) ((34 + glowPulse * 22.0F) * f1), 2);

        // Fit the logo inside its box, never larger than its own pixels.
        float scale = Math.min(1.0F, Math.min((this.btnW + 30) / (float) LOGO_W, LOGO_BOX_H / (float) LOGO_H));
        int drawW = Math.max(1, (int) (LOGO_W * scale));
        int drawH = Math.max(1, (int) (LOGO_H * scale));
        this.mc.getTextureManager().bindTexture(MINECRAFT_TITLE_TEXTURES);
        GlStateManager.enableBlend();
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, f1);
        blit(cx - drawW / 2, boxTop + (LOGO_BOX_H - drawH) / 2, drawW, drawH,
                0.0F, 0.0F, LOGO_W, LOGO_H, LOGO_W, LOGO_H);
    }

    /** Modern splash badge floating above the logo, with a soft pulse and glow. */
    private void renderSplash(float alpha) {
        if (this.splashText == null || this.splashText.isEmpty() || alpha <= 0.01F) {
            return;
        }
        long t = net.minecraft.util.Util.milliTime() - this.animStart;
        int cx = this.width / 2;
        int textW = this.font.getStringWidth(this.splashText);
        int w = textW + 24;
        int h = 16;
        int x = cx - w / 2;
        int y = this.groupTop - 22 + (int) (MathHelper.sin(t * 0.002F) * 1.5F);
        if (y < 4) {
            y = 4;
        }

        float pulse = 0.5F + 0.5F * MathHelper.sin(t * 0.004F);
        renderSoftGlow(cx, y + h / 2, w / 2 + 12, 11, 0x8FCBB6,
                (int) ((20.0F + 14.0F * pulse) * alpha), 2);

        fillRounded(x, y, w, h, withAlpha(0x0E1412, alpha * 0.86F));
        outlineRounded(x, y, w, h, withAlpha(0x8FCBB6, alpha * 0.72F), withAlpha(0x26332E, alpha * 0.72F));

        int ax = x + 9;
        int ay = y + h / 2;
        int accent = withAlpha(0x8FCBB6, alpha);
        fill(ax - 1, ay - 1, ax + 2, ay + 2, accent);
        fill(ax, ay - 2, ax + 1, ay + 3, accent);
        fill(ax - 2, ay, ax + 3, ay + 1, accent);

        this.font.drawStringWithShadow(this.splashText, (float) (x + 16), (float) (y + (h - 8) / 2),
                withAlpha(0xDCE8E2, alpha));
    }

    /** Small status pill under the link cards. Only drawn once setServerStatus / setServerOffline has been called. */
    private void renderServerPill(int mouseX, int mouseY, float alpha) {
        if (this.width < MIN_WIDTH_FOR_CORNERS || serverState == 0) {
            return;
        }
        int x = 8;
        int y = this.serverPillY();
        boolean hovered = this.isOverServerPill(mouseX, mouseY);
        boolean online = serverState == 1;

        fillRounded(x, y, CARD_W, 14, withAlpha(hovered ? 0x1B2723 : 0x0E1412, alpha * 0.9F));
        outlineRounded(x, y, CARD_W, 14, withAlpha(hovered ? 0x8FCBB6 : 0x26332E, alpha), withAlpha(0x26332E, alpha));

        float pulse = online ? 0.65F + 0.35F * MathHelper.sin((float) ((net.minecraft.util.Util.milliTime() - this.animStart) % 2000L) / 2000.0F * ((float) Math.PI * 2.0F)) : 1.0F;
        fill(x + 6, y + 5, x + 10, y + 9, withAlpha(online ? 0x5BE38C : 0xE35B5B, alpha * pulse));
        String text = online
                ? serverOnline + " / " + serverMax + (serverPing >= 0 ? "  \u2022  " + serverPing + " ms" : "")
                : "Server offline";
        this.drawString(this.font, text, x + 14, y + 3, withAlpha(online ? 0xDCE8E2 : 0xF0B4B4, alpha));
        if (hovered) {
            Mouse.showCursor(EnumCursorType.HAND);
        }
    }

    // ---------------------------------------------------------------------
    // Main render
    // ---------------------------------------------------------------------

    public void render(int rawMouseX, int rawMouseY, float partialTicks) {
        GlStateManager.enableAlphaTest();
        GlStateManager.enableBlend();

        // Parallax: ease toward the mouse, then shift the whole UI layer a few pixels the
        // opposite way. Mouse coordinates are corrected by the shift so hover and clicks line up.
        float targetX = MathHelper.clamp((rawMouseX - this.width * 0.5F) / Math.max(1.0F, this.width * 0.5F), -1.0F, 1.0F);
        float targetY = MathHelper.clamp((rawMouseY - this.height * 0.5F) / Math.max(1.0F, this.height * 0.5F), -1.0F, 1.0F);
        this.parX += (targetX - this.parX) * 0.08F;
        this.parY += (targetY - this.parY) * 0.08F;
        this.uiShiftX = (int) (-this.parX * UI_PARALLAX);
        this.uiShiftY = (int) (-this.parY * UI_PARALLAX);
        int mouseX = rawMouseX - this.uiShiftX;
        int mouseY = rawMouseY - this.uiShiftY;

        if (this.firstRenderTime == 0L && this.showFadeInAnimation) {
            this.firstRenderTime = net.minecraft.util.Util.milliTime();
        }
        float f = this.showFadeInAnimation ? (float) (net.minecraft.util.Util.milliTime() - this.firstRenderTime) / 1000.0F : 1.0F;
        float bgFade = MathHelper.clamp(f, 0.0F, 1.0F);

        // Background: the same full-screen artwork used by the loading screen.
        fill(0, 0, this.width, this.height, 0xFF000000);
        LoadingBackground.renderCover(this.width, this.height, bgFade);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
        if (EDGE_VIGNETTE) {
            this.renderVignette(bgFade);
        }
        this.renderUpdraft(rawMouseX, rawMouseY, bgFade);
        this.renderSpotlight(rawMouseX, rawMouseY, bgFade);

        float f1 = this.showFadeInAnimation ? MathHelper.clamp(f - 1.0F, 0.0F, 1.0F) : 1.0F;
        int l = MathHelper.ceil(f1 * 255.0F) << 24;
        if ((l & -67108864) != 0) {
            // Everything from here on is the UI layer, shifted by the parallax offset.
            GlStateManager.pushMatrix();
            GlStateManager.translatef((float) this.uiShiftX, (float) this.uiShiftY, 0.0F);
            GlStateManager.color4f(1.0F, 1.0F, 1.0F, f1);

            this.renderLogo(f1);
            this.renderSplash(f1);

            // Footer: version centered at the bottom, credit link bottom-right, studio line bottom-left.
            String version = EaglercraftVersion.projectForkName + " (" + EaglercraftVersion.projectForkVersion + ")"
                    + (this.mc.isDemo() ? " Demo" : "");
            this.drawCenteredString(this.font, version, this.width / 2, this.height - 10, withAlpha(0x8A9A93, f1));
            this.drawString(this.font, "CRAFTED BY UPDRAFT STUDIOS", 4, this.height - 10, withAlpha(0x5E6C66, f1));

            String lbl = "CREDITS.txt";
            int w = this.font.getStringWidth(lbl) * 3 / 4;
            boolean creditsHover = this.isOverCredits(mouseX, mouseY);
            if (creditsHover) {
                Mouse.showCursor(EnumCursorType.HAND);
            }
            GlStateManager.pushMatrix();
            GlStateManager.translated((double) (this.width - w - 4), (double) (this.height - 8), 0.0D);
            GlStateManager.scalef(0.75F, 0.75F, 0.75F);
            this.drawString(this.font, lbl, 0, 0, withAlpha(creditsHover ? 0xFFFFFF : 0x7C8A84, f1));
            GlStateManager.popMatrix();

            this.renderServerPill(mouseX, mouseY, f1);

            if (this.openGLWarning1 != null) {
                this.openGLWarning1.render(l);
            }

            for (Widget widget : this.buttons) {
                widget.setAlpha(f1);
            }

            if (this.updateOverlay != null) {
                this.updateOverlay.render(mouseX, mouseY, partialTicks);
            }

            super.render(mouseX, mouseY, partialTicks);

            GlStateManager.popMatrix();
        }
    }

    public boolean mouseClicked(double rawClickX, double rawClickY, int button) {
        // The UI is drawn shifted by the parallax offset, so move the click into the same space.
        double clickX = rawClickX - this.uiShiftX;
        double clickY = rawClickY - this.uiShiftY;

        if (this.isOverCredits(clickX, clickY)) {
            String resStr = EagRuntime.getResourceString("/assets/eagler/CREDITS.txt");
            if (resStr != null) {
                this.mc.displayGuiScreen(new CreditsScreen());
                return true;
            }
        }
        if (button == 0 && this.isOverServerPill(clickX, clickY)) {
            net.minecraft.client.mod.ModSounds.click(this.mc);
            this.mc.displayGuiScreen(new MultiplayerScreen(this));
            return true;
        }
        if (super.mouseClicked(clickX, clickY, button)) {
            return true;
        } else if (this.openGLWarning1 != null && this.openGLWarning1.mouseClicked(clickX, clickY)) {
            return true;
        }
        return false;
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
     * 16x16 pixel-art glyphs used on the buttons, so every action has a
     * recognisable icon without needing extra textures.
     */
    enum MenuIcon {
        SINGLEPLAYER(
                "................",
                ".....######.....",
                "....########....",
                "....########....",
                "....########....",
                ".....######.....",
                "................",
                "...##########...",
                "..############..",
                ".##############.",
                ".##############.",
                ".##############.",
                "..############..",
                "...##########...",
                "................",
                "................"),
        MULTIPLAYER(
                "................",
                "....###...###...",
                "...#####.#####..",
                "...#####.#####..",
                "....###...###...",
                "................",
                "...####..####...",
                "..######.######.",
                "..######.######.",
                "..#####..#####..",
                "..####....####..",
                "..###......###..",
                "................",
                "................",
                "................",
                "................"),
        DISCORD(
                "................",
                "...##########...",
                "..############..",
                ".##############.",
                ".##############.",
                ".##############.",
                ".##############.",
                ".##############.",
                ".##############.",
                ".###########....",
                ".##########.....",
                ".########.......",
                ".#####..........",
                ".###............",
                "................",
                "................"),
        OPTIONS(
                "................",
                ".....##..##.....",
                ".....##..##.....",
                "...############.",
                "..###..##..###..",
                ".###...##...###.",
                "#####.####.#####",
                ".##############.",
                ".##############.",
                "#####.####.#####",
                ".###...##...###.",
                "..###..##..###..",
                "...############.",
                ".....##..##.....",
                ".....##..##.....",
                "................"),
        PLAY(
                "................",
                "....##..........",
                "....####........",
                "....######......",
                "....########....",
                "....##########..",
                "....############",
                "....############",
                "....##########..",
                "....########....",
                "....######......",
                "....####........",
                "....##..........",
                "................",
                "................",
                "................"),
        MODS(
                "................",
                "................",
                "..######..######",
                "..######..######",
                "..######..######",
                "..######..######",
                "..######..######",
                "................",
                "..######..######",
                "..######..######",
                "..######..######",
                "..######..######",
                "..######..######",
                "................",
                "................",
                "................"),
        HOME(
                "................",
                ".......##.......",
                "......####......",
                ".....######.....",
                "....########....",
                "...##########...",
                "..############..",
                ".##############.",
                ".##############.",
                ".##############.",
                ".##..##..##..##.",
                ".##..##..##..##.",
                ".##..##..##..##.",
                ".##############.",
                ".##############.",
                "................"),
        TRASH(
                "................",
                "...##########...",
                "..############..",
                ".....######.....",
                "....########....",
                "....########....",
                "....########....",
                "....########....",
                "....########....",
                "....########....",
                "....########....",
                ".....######.....",
                "................",
                "................",
                "................",
                "................"),
        QUIT(
                "................",
                ".......##.......",
                ".......##.......",
                "....##.##.##....",
                "...##..##..##...",
                "..##...##...##..",
                "..##........##..",
                ".##..........##.",
                ".##..........##.",
                ".##..........##.",
                "..##........##..",
                "..##........##..",
                "...##......##...",
                "....########....",
                "................",
                "................");

        private final String[] rows;

        MenuIcon(String... rows) {
            this.rows = rows;
        }

        int width() {
            return this.rows[0].length();
        }

        int height() {
            return this.rows.length;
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

    /**
     * Base for every button on this screen. Handles the staggered entrance (a short slide plus
     * fade when the menu opens) and the smooth hover blend that the pill renderer uses.
     */
    abstract static class AnimButton extends Button {
        private float hoverProgress = 0.0F;
        private long lastFrameTime = 0L;
        private int order = 0;
        private int fromX = 0;
        private int fromY = 0;
        /** Results of updateAnim() for the current frame. */
        float hoverEased = 0.0F;
        float entranceEased = 1.0F;
        int offX = 0;
        int offY = 0;

        AnimButton(int x, int y, int width, int height, String text, Button.IPressable onPress) {
            super(x, y, width, height, text, onPress);
        }

        /** Sets the entrance: stagger order (70 ms apart) and the pixel offset it slides in from. */
        AnimButton enter(int order, int fromX, int fromY) {
            this.order = order;
            this.fromX = fromX;
            this.fromY = fromY;
            return this;
        }

        void updateAnim() {
            long now = net.minecraft.util.Util.milliTime();

            if (MainMenuScreen.entranceStart == 0L) {
                MainMenuScreen.entranceStart = now;
            }
            float p = MathHelper.clamp((now - MainMenuScreen.entranceStart - this.order * 70L) / 380.0F, 0.0F, 1.0F);
            this.entranceEased = 1.0F - (1.0F - p) * (1.0F - p) * (1.0F - p);
            this.offX = (int) ((1.0F - this.entranceEased) * this.fromX);
            this.offY = (int) ((1.0F - this.entranceEased) * this.fromY);

            // Hover blend: about 150 ms to fully fade in or out.
            float dt = this.lastFrameTime == 0L ? 0.0F : Math.min(0.1F, (now - this.lastFrameTime) / 1000.0F);
            this.lastFrameTime = now;
            float target = (this.isHovered() && this.active) ? 1.0F : 0.0F;
            float step = dt / 0.15F;
            this.hoverProgress += MathHelper.clamp(target - this.hoverProgress, -step, step);
            this.hoverEased = this.hoverProgress * this.hoverProgress * (3.0F - 2.0F * this.hoverProgress);
        }

        int textColor() {
            int base = net.minecraft.client.gui.theme.ClientTheme.buttonTextColor(this.isHovered(), this.active);
            return base & 0xFFFFFF;
        }
    }

    /** Main stack button: icon and label centered together, like a pill. */
    static class MenuButton extends AnimButton {
        private final MenuIcon icon;

        MenuButton(int x, int y, int width, int height, String text, MenuIcon icon, Button.IPressable onPress) {
            super(x, y, width, height, text, onPress);
            this.icon = icon;
        }

        @Override
        public void renderButton(int mouseX, int mouseY, float partialTicks) {
            Minecraft minecraft = Minecraft.getInstance();
            this.updateAnim();
            int dx = this.x + this.offX;
            int dy = this.y + this.offY;
            float drawAlpha = this.alpha * this.entranceEased;

            GlStateManager.disableDepthTest();
            renderPill(dx, dy, this.width, this.height, this.hoverEased, this.active, drawAlpha);

            int argb = withAlpha(this.textColor(), drawAlpha);
            String text = this.getMessage();
            int textW = minecraft.fontRenderer.getStringWidth(text);
            int iconW = this.icon != null ? this.icon.width() : 0;
            int iconH = this.icon != null ? this.icon.height() : 0;
            int gap = this.icon != null ? 6 : 0;
            int groupW = iconW + gap + textW;
            int startX = dx + (this.width - groupW) / 2;
            int textY = dy + (this.height - 8) / 2;
            if (this.icon != null) {
                this.icon.draw(startX, dy + (this.height - iconH) / 2, argb);
                startX += iconW + gap;
            }
            this.drawString(minecraft.fontRenderer, text, startX, textY, argb);
        }
    }

    /** Top-left card: icon, a title line, and a smaller subtitle (e.g. the address). */
    static class LinkCard extends AnimButton {
        private final MenuIcon icon;
        private final String title;
        private final String subtitle;

        LinkCard(int x, int y, int width, int height, String title, String subtitle, MenuIcon icon, Button.IPressable onPress) {
            super(x, y, width, height, "", onPress);
            this.icon = icon;
            this.title = title;
            this.subtitle = subtitle;
        }

        @Override
        public void renderButton(int mouseX, int mouseY, float partialTicks) {
            Minecraft minecraft = Minecraft.getInstance();
            this.updateAnim();
            int dx = this.x + this.offX;
            int dy = this.y + this.offY;
            float drawAlpha = this.alpha * this.entranceEased;

            GlStateManager.disableDepthTest();
            renderPill(dx, dy, this.width, this.height, this.hoverEased, this.active, drawAlpha);

            int main = withAlpha(this.textColor(), drawAlpha);
            int dim = withAlpha(0x8A9A93, drawAlpha);
            this.icon.draw(dx + 8, dy + (this.height - this.icon.height()) / 2, main);
            int textX = dx + 8 + this.icon.width() + 6;
            int maxW = this.width - 30;
            this.drawString(minecraft.fontRenderer, minecraft.fontRenderer.trimStringToWidth(this.title, maxW), textX, dy + 4, main);
            this.drawString(minecraft.fontRenderer, minecraft.fontRenderer.trimStringToWidth(this.subtitle, maxW), textX, dy + 13, dim);
        }
    }

    /** Square button with just an icon. */
    static class IconButton extends AnimButton {
        private final MenuIcon icon;

        IconButton(int x, int y, int width, int height, MenuIcon icon, Button.IPressable onPress) {
            super(x, y, width, height, "", onPress);
            this.icon = icon;
        }

        @Override
        public void renderButton(int mouseX, int mouseY, float partialTicks) {
            this.updateAnim();
            int dx = this.x + this.offX;
            int dy = this.y + this.offY;
            float drawAlpha = this.alpha * this.entranceEased;

            GlStateManager.disableDepthTest();
            renderPill(dx, dy, this.width, this.height, this.hoverEased, this.active, drawAlpha);
            this.icon.draw(dx + (this.width - this.icon.width()) / 2, dy + (this.height - this.icon.height()) / 2,
                    withAlpha(this.textColor(), drawAlpha));
        }
    }

    /** Top-right chip: your skin's face and your username. Click to edit your profile. */
    static class ProfileChip extends AnimButton {
        ProfileChip(int x, int y, int width, int height, Button.IPressable onPress) {
            super(x, y, width, height, "", onPress);
        }

        @Override
        public void renderButton(int mouseX, int mouseY, float partialTicks) {
            Minecraft minecraft = Minecraft.getInstance();
            this.updateAnim();
            int dx = this.x + this.offX;
            int dy = this.y + this.offY;
            float drawAlpha = this.alpha * this.entranceEased;

            GlStateManager.disableDepthTest();
            renderPill(dx, dy, this.width, this.height, this.hoverEased, this.active, drawAlpha);

            int head = this.height - 8;
            int headX = dx + 4;
            int headY = dy + 4;
            GlStateManager.enableBlend();
            GlStateManager.color4f(1.0F, 1.0F, 1.0F, drawAlpha);
            minecraft.getTextureManager().bindTexture(EaglerProfile.getActiveSkinResourceLocation());
            blit(headX, headY, head, head, 8.0F, 8.0F, 8, 8, 64, 64);
            blit(headX, headY, head, head, 40.0F, 8.0F, 8, 8, 64, 64);
            GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);

            String name = minecraft.fontRenderer.trimStringToWidth(EaglerProfile.getName(), this.width - head - 14);
            this.drawString(minecraft.fontRenderer, name, headX + head + 5, dy + (this.height - 8) / 2,
                    withAlpha(this.textColor(), drawAlpha));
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