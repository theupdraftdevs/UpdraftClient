package net.minecraft.client.gui.screen;

import com.mojang.blaze3d.platform.GLX;
import com.mojang.blaze3d.platform.GlStateManager;
import net.eymenwsmc.Util;
import net.eymenwsmc.gui.CreditsScreen;
import net.eymenwsmc.gui.UpdateOverlay;
import net.eymenwsmc.java.CompletableFuture;
import net.eymenwsmc.network.NetworkHandler;
import net.eymenwsmc.socials.GuiSocialInfoScreen;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.EaglercraftVersion;
import net.lax1dude.eaglercraft.Mouse;
import net.lax1dude.eaglercraft.internal.EnumCursorType;
import net.lax1dude.eaglercraft.profile.EaglerProfile;
import net.lax1dude.eaglercraft.profile.GuiScreenEditProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.widget.Widget;
import net.minecraft.client.renderer.RenderSkybox;
import net.minecraft.client.renderer.RenderSkyboxCube;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StringUtils;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.storage.SaveFormat;
import net.minecraft.world.storage.WorldInfo;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Executor;

/**
 * Updraft launcher-style main menu: a top navigation bar with Updraft branding,
 * a holiday 3D panorama scene with the player's skin and advent calendar, a
 * bottom-left media/social/profile dock, and a bottom-right play/server dock.
 */
@OnlyIn(Dist.CLIENT)
public class MainMenuScreen extends Screen {

    // ---------------------------------------------------------------------
    // Settings & assets
    // ---------------------------------------------------------------------

    private static final String DISCORD_URL = "https://dsc.gg/updraft";
    private static final String DISCORD_TEXT = "dsc.gg/updraft";
    private static final String UPDRAFT_URL = "https://github.com/theupdraftdevs/UpdraftClient";

    private static final ResourceLocation UPDRAFT_EMBLEM = new ResourceLocation("textures/gui/title/updraft_emblem.png");
    private static final ResourceLocation MINECRAFT_TITLE_TEXTURES = new ResourceLocation("textures/gui/title/minecraft.png");
    private static final ResourceLocation MINECRAFT_TITLE_EDITION = new ResourceLocation("textures/gui/title/edition.png");
    public static final RenderSkyboxCube PANORAMA_RESOURCES = new RenderSkyboxCube(new ResourceLocation("textures/gui/title/background/panorama"));

    /** Updraft accent kept alongside the launcher's blue selection accent. */
    private static final int BLUE = 0x2C4BFF;
    private static final int BLUE_DEEP = 0x3B4F98;
    private static final int MINT = 0x35EFCB;
    private static final int PANEL = 0x0D1420;
    private static final int PANEL_LIGHT = 0x162131;
    private static final int BORDER = 0x3A4A63;
    private static final int TEXT = 0xFFFFFF;
    private static final int TEXT_DIM = 0x9BA9BC;

    private static final String[] TABS = new String[] { "Play", "Wardrobe", "Marketplace", "Social", "Stats", "News" };

    private static final String[] SPLASHES = new String[] {
            "Now with mods!", "Powered by Updraft!", "Made by Updraft Studios!",
            "Fabric, but in your browser!", "Zero installs required!", "Built different!"
    };
    private final String splashText;

    // ---------------------------------------------------------------------

    private final RenderSkybox panorama = new RenderSkybox(PANORAMA_RESOURCES);
    private final boolean showTitleWronglySpelled;
    private final boolean showFadeInAnimation;
    private final long animStart = net.minecraft.util.Util.milliTime();
    private long firstRenderTime;

    private MainMenuScreen.WarningDisplay openGLWarning1;
    private Button buttonResetDemo;
    private UpdateOverlay updateOverlay;
    private boolean updateCheckRequested = false;
    private boolean updateAvailable = false;
    private String updateDownloadUrl = null;

    // Layout ---------------------------------------------------------------

    private float s = 1.0F;
    private int pad;
    private int topBarH;
    private int bottomH;
    private String activeTab = "Play";
    private boolean multiplayerMode = true;
    private boolean muted = false;
    private boolean mediaPlaying = false;
    private int notificationCount = 1;
    private String toast = null;
    private long toastUntil = 0L;

    private static int serverState = 0; // 0 unknown, 1 online, 2 offline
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

    public static void setServerOffline() {
        serverState = 2;
    }

    private final List<HitBox> hits = new ArrayList<HitBox>();
    private int lastMouseX = -1;
    private int lastMouseY = -1;

    private static final class HitBox {
        final int x, y, w, h;
        final Runnable action;
        final String tooltip;
        HitBox(int x, int y, int w, int h, Runnable action, String tooltip) {
            this.x = x; this.y = y; this.w = w; this.h = h;
            this.action = action; this.tooltip = tooltip;
        }
        boolean contains(int mx, int my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private void hit(int x, int y, int w, int h, Runnable action, String tooltip) {
        hits.add(new HitBox(x, y, w, h, action, tooltip));
    }

    private HitBox hoveredHit(int mx, int my) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            if (hits.get(i).contains(mx, my)) {
                return hits.get(i);
            }
        }
        return null;
    }

    private void showToast(String message) {
        this.toast = message;
        this.toastUntil = net.minecraft.util.Util.milliTime() + 3200L;
    }

    public MainMenuScreen() {
        this(false);
    }

    public MainMenuScreen(boolean fadeIn) {
        super(new TranslationTextComponent("narrator.screen.title"));
        this.showFadeInAnimation = fadeIn;
        this.showTitleWronglySpelled = (double) (new Random()).nextFloat() < 1.0E-4D;
        this.splashText = SPLASHES[new Random().nextInt(SPLASHES.length)];
        if (!GLX.supportsOpenGL2()) {
            this.openGLWarning1 = new MainMenuScreen.WarningDisplay(
                    (new TranslationTextComponent("title.oldgl.eol.line1")).applyTextStyle(TextFormatting.RED).applyTextStyle(TextFormatting.BOLD),
                    (new TranslationTextComponent("title.oldgl.eol.line2")).applyTextStyle(TextFormatting.RED).applyTextStyle(TextFormatting.BOLD),
                    "https://help.mojang.com/customer/portal/articles/325948?ref=game");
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
        return CompletableFuture.allOf(
                texMngr.loadAsync(UPDRAFT_EMBLEM, backgroundExecutor),
                texMngr.loadAsync(MINECRAFT_TITLE_TEXTURES, backgroundExecutor),
                texMngr.loadAsync(MINECRAFT_TITLE_EDITION, backgroundExecutor),
                PANORAMA_RESOURCES.loadAsync(texMngr, backgroundExecutor));
    }

    public boolean isPauseScreen() {
        return false;
    }

    public boolean shouldCloseOnEsc() {
        return false;
    }

    protected void init() {
        float guiScale = (float) this.mc.mainWindow.getGuiScaleFactor();
        float containFit = Math.min(this.width / 1240.0F, this.height / 720.0F);
        this.s = Math.max(0.42F, Math.min(guiScale / 2.0F * 0.88F, containFit));
        this.pad = Math.max(8, (int) (20 * (guiScale / 2.0F)));
        this.topBarH = Math.max(32, (int) (52 * s));
        this.bottomH = Math.max(140, (int) (280 * s));

        if (this.openGLWarning1 != null) {
            this.openGLWarning1.init(this.topBarH + (int) (40 * s));
        }
        if (this.updateOverlay == null) {
            this.updateOverlay = new UpdateOverlay();
        }
        this.addButton(this.updateOverlay.getDownloadButton());
        this.updateCheckRequested = false;
    }

    // ---------------------------------------------------------------------
    // Drawing primitives
    // ---------------------------------------------------------------------

    private static int lerpColor(int from, int to, float t) {
        int r = (int) (((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * t);
        int g = (int) (((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * t);
        int b = (int) ((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
        return (r << 16) | (g << 8) | b;
    }

    private static int withAlpha(int rgb, float alpha) {
        int a = MathHelper.clamp((int) (alpha * 255.0F), 8, 255);
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    private static void fillRounded(int x, int y, int w, int h, int r, int color) {
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        for (int row = 0; row < h; row++) {
            int d = Math.min(row, h - 1 - row);
            int inset = 0;
            if (d < r) {
                float v = r - d - 0.5F;
                inset = (int) (r - MathHelper.sqrt(Math.max(0.0F, r * r - v * v)));
            }
            AbstractGui.fill(x + inset, y + row, x + w - inset, y + row + 1, color);
        }
    }

    private static void renderSoftGlow(int cx, int cy, int rx, int ry, int rgb, int peakAlpha, int rowStep) {
        final int layers = 6;
        int a = Math.max(1, peakAlpha / layers);
        int color = (a << 24) | (rgb & 0xFFFFFF);
        for (int layer = 0; layer < layers; layer++) {
            float scale = 1.0F - layer / (float) layers;
            int lrx = (int) (rx * scale);
            int lry = (int) (ry * scale);
            if (lry < rowStep) continue;
            for (int dy = -lry; dy < lry; dy += rowStep) {
                float t = dy / (float) lry;
                int hw = (int) (lrx * MathHelper.sqrt(Math.max(0.0F, 1.0F - t * t)));
                if (hw > 0) {
                    AbstractGui.fill(cx - hw, cy + dy, cx + hw, cy + dy + rowStep, color);
                }
            }
        }
    }

    /** Dark glass surface with subtle border and hover highlight. */
    private static void renderPanel(int x, int y, int w, int h, int r, float hover, float alpha, boolean accent) {
        int a = MathHelper.ceil(alpha * 255.0F);
        if (a <= 0) return;
        fillRounded(x, y + 2, w, h, r, withAlpha(0x05080D, alpha * 0.35F));
        fillRounded(x, y, w, h, r, withAlpha(accent && hover > 0.01F ? BLUE : BORDER, alpha * (0.24F + hover * 0.45F)));
        fillRounded(x + 1, y + 1, w - 2, h - 2, Math.max(0, r - 1),
                withAlpha(lerpColor(PANEL, PANEL_LIGHT, hover * 0.6F), alpha * 0.90F));
    }

    private void drawScaledString(String text, int x, int y, float scale, int color, boolean shadow, boolean bold) {
        String s2 = bold ? "§l" + text : text;
        GlStateManager.pushMatrix();
        GlStateManager.translatef((float) x, (float) y, 0.0F);
        GlStateManager.scalef(scale, scale, scale);
        if (shadow) {
            this.font.drawStringWithShadow(s2, 1.0F, 1.0F, color);
        } else {
            this.font.drawString(s2, 0.0F, 0.0F, color);
        }
        GlStateManager.popMatrix();
    }

    private int stringW(String text, float scale, boolean bold) {
        return (int) (this.font.getStringWidth(bold ? "§l" + text : text) * scale);
    }

    private void drawCenteredScaled(String text, int cx, int y, float scale, int color, boolean bold) {
        drawScaledString(text, cx - stringW(text, scale, bold) / 2, y, scale, color, false, bold);
    }

    private void drawEmblem(int x, int y, int size, float alpha) {
        this.mc.getTextureManager().bindTexture(UPDRAFT_EMBLEM);
        GlStateManager.enableBlend();
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, alpha);
        blit(x, y, size, size, 0.0F, 0.0F, 128, 128, 128, 128);
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** Draws the active skin's head + torso as a textured 2.5D figure, with a Santa hat. */
    private void drawSkinFigure(int cx, int baseY, int height, float alpha, String nametag) {
        int unit = Math.max(2, height / 20);
        int head = unit * 8;
        int bodyW = unit * 8;
        int bodyH = unit * 12;
        int left = cx - bodyW / 2 - unit * 4;
        int top = baseY - height;

        GlStateManager.enableBlend();
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, alpha);
        this.mc.getTextureManager().bindTexture(EaglerProfile.getActiveSkinResourceLocation());

        // Head (front + hat layer), arms, torso, legs from a 64x64 skin.
        blit(cx - head / 2, top, head, head, 8.0F, 8.0F, 8, 8, 64, 64);
        blit(cx - head / 2 - 1, top - 1, head + 2, head + 2, 40.0F, 8.0F, 8, 8, 64, 64);
        blit(left, top + head, unit * 4, bodyH - unit * 2, 44.0F, 20.0F, 4, 12, 64, 64);
        blit(left + unit * 12, top + head, unit * 4, bodyH - unit * 2, 44.0F, 20.0F, 4, 12, 64, 64);
        blit(cx - bodyW / 2, top + head, bodyW, bodyH - unit * 2, 20.0F, 20.0F, 8, 12, 64, 64);
        blit(cx - bodyW / 2, baseY - unit * 6, unit * 4, unit * 6, 4.0F, 20.0F, 4, 12, 64, 64);
        blit(cx + 0, baseY - unit * 6, unit * 4, unit * 6, 4.0F, 20.0F, 4, 12, 64, 64);
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);

        // Santa hat: red cone + white brim + white pom.
        int hatBase = top + unit;
        AbstractGui.fill(cx - head / 2 - unit / 2, hatBase - unit, cx + head / 2 + unit / 2, hatBase, withAlpha(0xF5F7FA, alpha));
        for (int i = 0; i < 5; i++) {
            int w = (head + unit) - i * (unit * 3 / 2);
            AbstractGui.fill(cx - w / 2, hatBase - unit - (i + 1) * unit, cx + w / 2, hatBase - unit - i * unit, withAlpha(0xD83232, alpha));
        }
        int pom = Math.max(2, unit * 2);
        AbstractGui.fill(cx + head / 4, hatBase - unit * 6 - pom, cx + head / 4 + pom, hatBase - unit * 6, withAlpha(0xFFFFFF, alpha));

        if (nametag != null && !nametag.isEmpty()) {
            int tw = this.font.getStringWidth(nametag) + 8;
            int ty = top - 14;
            fillRounded(cx - tw / 2, ty, tw, 12, 3, withAlpha(0x0A0F18, alpha * 0.78F));
            drawCenteredScaled(nametag, cx, ty + 2, 1.0F, withAlpha(TEXT, alpha), false);
        }
    }

    // ---------------------------------------------------------------------
    // Background: rotating 3D panorama + holiday scene props
    // ---------------------------------------------------------------------

    private void renderBackground(float partialTicks, float fade, int mx, int my) {
        GlStateManager.disableAlphaTest();
        GlStateManager.enableBlend();
        this.panorama.render(partialTicks, fade);
        GlStateManager.enableAlphaTest();

        // Orange dusk sky tint + snowy blue lower wash.
        fillGradient(0, 0, this.width, this.height, withAlpha(0x9B461C, 0.20F * fade), withAlpha(0x101B33, 0.48F * fade));
        fillGradient(0, this.height * 2 / 3, this.width, this.height, 0x00000000, withAlpha(0x1A2A45, 0.35F * fade));
        renderSoftGlow((int) (this.width * 0.20F), (int) (this.height * 0.16F), (int) (this.width * 0.36F), (int) (this.width * 0.20F), 0xFF8A30, (int) (34 * fade), 4);
        renderSoftGlow((int) (this.width * 0.82F), (int) (this.height * 0.80F), (int) (this.width * 0.30F), (int) (this.width * 0.18F), BLUE, (int) (28 * fade), 4);

        // Snow specks drifting across the scene.
        long time = net.minecraft.util.Util.milliTime() - this.animStart;
        for (int i = 0; i < 46; i++) {
            int h = i * 374761393 + 668265263;
            h = (h ^ (h >>> 13)) * 1274126177;
            h ^= h >>> 16;
            float r1 = (h & 0xFF) / 255.0F;
            float r2 = ((h >>> 8) & 0xFF) / 255.0F;
            float r3 = ((h >>> 16) & 0xFF) / 255.0F;
            float depth = 0.35F + r3 * 0.65F;
            double travel = this.height + 30.0D;
            double t = (time * (0.008D + 0.014D * depth) + r2 * travel) % travel;
            int x = (int) (r1 * this.width + Math.sin(time * 0.0006D + i) * 12.0D);
            int y = (int) t;
            int a = (int) ((55 + 85 * depth) * fade);
            AbstractGui.fill(x, y, x + (depth > 0.75F ? 2 : 1), y + (depth > 0.75F ? 2 : 1), withAlpha(0xE6F2FF, a / 255.0F));
        }

        // Snowy ground silhouette along the bottom + warm torches.
        int groundY = this.height - (int) (54 * s);
        fillGradient(0, groundY - (int) (22 * s), this.width, this.height, 0x00000000, withAlpha(0xCBDCEF, 0.20F * fade));
        for (int tx : new int[] { (int) (this.width * 0.14F), (int) (this.width * 0.86F) }) {
            int ty = groundY - (int) (16 * s);
            renderSoftGlow(tx, ty - (int) (8 * s), (int) (36 * s), (int) (28 * s), 0xFF9B36, (int) (75 * fade), 2);
            AbstractGui.fill(tx - 1, ty, tx + 1, ty + (int) (16 * s), withAlpha(0x53341C, fade));
            AbstractGui.fill(tx - 2, ty - (int) (6 * s), tx + 2, ty, withAlpha(0xFFC24A, fade));
        }
    }

    /** Holiday center scene: advent calendar, Santa-hat player, tree and blue presents. */
    private void renderCenterScene(float alpha, int mx, int my) {
        int cx = this.width / 2;
        int midY = (this.topBarH + (this.height - bottomH())) / 2;
        int unit = Math.max(2, (int) (3 * s));

        // Holiday tree to the right of the character.
        int treeX = cx + (int) (196 * s);
        int treeBase = (int) (this.height - (int) (bottomH() * 0.42F));
        int treeH = (int) (150 * s);
        AbstractGui.fill(treeX - unit, treeBase, treeX + unit, treeBase + (int) (16 * s), withAlpha(0x4A321C, alpha));
        for (int layer = 0; layer < 4; layer++) {
            int ly = treeBase - treeH + layer * (treeH / 4);
            int half = (int) ((18 + layer * 16) * s);
            for (int row = 0; row < treeH / 4 + (int) (12 * s); row++) {
                int w = (int) (half * (row + 1) / (float) (treeH / 4 + 12 * s));
                AbstractGui.fill(treeX - w, ly + row, treeX + w, ly + row + 1, withAlpha(0x20583B, alpha));
            }
            AbstractGui.fill(treeX - half, ly, treeX + half, ly + Math.max(1, unit / 2), withAlpha(0xE8F4FF, alpha * 0.9F));
        }
        for (int i = 0; i < 7; i++) {
            int ox = treeX + (int) (Math.sin(i * 2.3D) * 34 * s);
            int oy = treeBase - treeH + (int) ((24 + i * 17) * s);
            int o = Math.max(2, unit);
            AbstractGui.fill(ox, oy, ox + o, oy + o, withAlpha(i % 2 == 0 ? 0x35EFCB : 0xFFD45B, alpha));
        }

        // Blue presents at the tree's base.
        drawPresent(treeX - (int) (46 * s), treeBase - (int) (20 * s), (int) (30 * s), (int) (20 * s), alpha);
        drawPresent(treeX + (int) (10 * s), treeBase - (int) (26 * s), (int) (36 * s), (int) (26 * s), alpha);

        // Advent calendar board to the left of the character.
        int boardW = (int) (172 * s);
        int boardH = (int) (124 * s);
        int boardX = cx - (int) (340 * s);
        int boardY = midY - boardH / 2;
        renderPanel(boardX, boardY, boardW, boardH, (int) (8 * s), 0.0F, alpha * 0.95F, false);
        drawScaledString("ADVENT CALENDAR", boardX + (int) (10 * s), boardY + (int) (8 * s), 1.15F * s, withAlpha(TEXT, alpha), false, true);
        int cell = (int) (22 * s);
        int gap = (int) (3 * s);
        int gx = boardX + (int) (12 * s);
        int gy = boardY + (int) (24 * s);
        for (int i = 0; i < 24; i++) {
            int col = i % 6;
            int row = i / 6;
            int x = gx + col * (cell + gap);
            int y = gy + row * (cell + gap);
            boolean ready = (i + 1) == 15;
            fillRounded(x, y, cell, cell, (int) (2 * s), withAlpha(ready ? BLUE : PANEL_LIGHT, alpha * (ready ? 0.95F : 0.85F)));
            String label = String.valueOf(i + 1);
            drawCenteredScaled(label, x + cell / 2, y + (cell - (int) (8 * s)) / 2, 0.9F * s, withAlpha(ready ? TEXT : TEXT_DIM, alpha), false);
        }
        String doorLabel = "Door 15 is ready \u2192";
        int btnY = boardY + boardH + (int) (8 * s);
        int btnH = (int) (24 * s);
        boolean doorHover = mx >= boardX && mx < boardX + boardW && my >= btnY && my < btnY + btnH;
        fillRounded(boardX, btnY, boardW, btnH, (int) (5 * s), withAlpha(doorHover ? 0x3C60FF : BLUE, alpha));
        drawCenteredScaled(doorLabel, boardX + boardW / 2, btnY + (btnH - (int) (8 * s)) / 2, 1.05F * s, withAlpha(TEXT, alpha), false);
        hit(boardX, btnY, boardW, btnH, () -> showToast("Door 15 is ready! Check the Updraft Discord for holiday drops."), "Open Door 15");

        // Player character with Santa hat and nametag.
        int figH = (int) (132 * s);
        int figY = (int) (this.height - bottomH() - (int) (10 * s));
        String name = EaglerProfile.getName();
        drawSkinFigure(cx, figY, figH, alpha, name + ", You");
        hit(cx - (int) (48 * s), figY - figH, (int) (96 * s), figH,
                () -> this.mc.displayGuiScreen(new GuiScreenEditProfile(this)), "Edit profile");

        // Updraft wordmark + splash above the character.
        drawScaledString("UPDRAFT", cx - stringW("UPDRAFT", 2.4F * s, true) / 2,
                midY - (int) (118 * s), 2.4F * s, withAlpha(0x0A0F18, alpha * 0.45F), false, true);
        drawScaledString("UPDRAFT", cx - stringW("UPDRAFT", 2.4F * s, true) / 2 - 1,
                midY - (int) (118 * s) - 1, 2.4F * s, withAlpha(MINT, alpha), false, true);
        drawCenteredScaled(this.splashText, cx, midY - (int) (92 * s), 0.95F * s, withAlpha(TEXT_DIM, alpha * 0.9F), false);
    }

    private void drawPresent(int x, int y, int w, int h, float alpha) {
        fillRounded(x, y, w, h, 2, withAlpha(0x2B64D8, alpha));
        fillRounded(x, y, w, Math.max(3, h / 5), 2, withAlpha(0x1B49B0, alpha));
        AbstractGui.fill(x + w / 2 - 2, y, x + w / 2 + 2, y + h, withAlpha(0xDCE8FF, alpha));
    }

    private int bottomH() {
        return Math.min(this.height - this.topBarH - 20, this.bottomH);
    }

    // ---------------------------------------------------------------------
    // Top bar
    // ---------------------------------------------------------------------

    private void renderTopBar(float alpha, int mx, int my) {
        int h = this.topBarH;
        fill(0, 0, this.width, h, withAlpha(0x0A111C, alpha * 0.88F));
        fill(0, h - 1, this.width, h, withAlpha(BLUE, alpha * 0.45F));

        // Left: Updraft logo + wordmark.
        int logo = Math.max(16, h - (int) (18 * s));
        int logoX = this.pad;
        int logoY = (h - logo) / 2;
        drawEmblem(logoX, logoY, logo, alpha);
        drawScaledString("UPDRAFT", logoX + logo + (int) (8 * s), (h - (int) (12 * s)) / 2 - 1,
                1.4F * s, withAlpha(TEXT, alpha), false, true);
        hit(logoX, logoY, logo + stringW("UPDRAFT", 1.4F * s, true) + (int) (12 * s), h,
                () -> showToast("Updraft Client  |  " + EaglercraftVersion.projectForkVersion), "Updraft Client");

        // Center: navigation tabs.
        int tabW = (int) (86 * s);
        int totalW = tabW * TABS.length;
        int startX = (this.width - totalW) / 2;
        for (int i = 0; i < TABS.length; i++) {
            final String tab = TABS[i];
            int x = startX + i * tabW;
            boolean selected = tab.equals(this.activeTab);
            boolean hover = mx >= x && mx < x + tabW && my >= 0 && my < h;
            int color = selected ? TEXT : (hover ? 0xD4DFEE : TEXT_DIM);
            drawCenteredScaled(tab, x + tabW / 2, (h - (int) (9 * s)) / 2 - 1,
                    1.1F * s, withAlpha(color, alpha), selected);
            if (selected) {
                AbstractGui.fill(x + (int) (10 * s), h - 3, x + tabW - (int) (10 * s), h, withAlpha(BLUE, alpha));
            }
            hit(x, 0, tabW, h, () -> onTab(tab), tab);
        }

        // Right: icon controls + profile + window buttons.
        int size = Math.max(20, h - (int) (14 * s));
        int y = (h - size) / 2;
        int right = this.width - this.pad;
        int gap = Math.max(2, (int) (4 * s));

        right -= size;
        drawTopIcon(right, y, size, alpha, Glyph.CLOSE, "Quit Game", () -> this.mc.shutdown());
        right -= gap + size;
        drawTopIcon(right, y, size, alpha, Glyph.FULLSCREEN, "Fullscreen", () -> this.mc.mainWindow.toggleFullscreen());

        int profileW = (int) (104 * s);
        right -= gap + profileW;
        renderPanel(right, y, profileW, size, (int) (5 * s), 0.0F, alpha * 0.8F, false);
        int head = size - 4;
        GlStateManager.enableBlend();
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, alpha);
        this.mc.getTextureManager().bindTexture(EaglerProfile.getActiveSkinResourceLocation());
        blit(right + 2, y + 2, head, head, 8.0F, 8.0F, 8, 8, 64, 64);
        blit(right + 2, y + 2, head, head, 40.0F, 8.0F, 8, 8, 64, 64);
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
        String pname = this.font.trimStringToWidth(EaglerProfile.getName(), profileW - head - 10);
        drawScaledString(pname, right + head + 7, y + (size - 8) / 2, 1.0F, withAlpha(TEXT, alpha), false, false);
        hit(right, y, profileW, size, () -> this.mc.displayGuiScreen(new GuiScreenEditProfile(this)), "Edit profile");
        right -= gap;

        right -= size;
        drawTopIcon(right, y, size, alpha, Glyph.MORE, "More", () -> this.mc.displayGuiScreen(new CreditsScreen()));
        right -= gap + size;
        drawTopIcon(right, y, size, alpha, Glyph.GEAR, "Settings", () -> this.mc.displayGuiScreen(new OptionsScreen(this, this.mc.gameSettings)));
        right -= gap + size;
        drawTopIcon(right, y, size, alpha, Glyph.SLIDERS, "Mods & Options", () -> this.mc.displayGuiScreen(new ModsScreen(this)));
        right -= gap + size;
        drawTopIcon(right, y, size, alpha, Glyph.BELL, "Notifications", () -> showToast(updateAvailable ? "Update available! See the update panel." : "No new notifications."));
        right -= gap + size;
        drawTopIcon(right, y, size, alpha, Glyph.DISCORD, "Join Discord: " + DISCORD_TEXT, () -> EagRuntime.openLink(DISCORD_URL));
    }

    private void drawTopIcon(int x, int y, int size, float alpha, Glyph glyph, String tooltip, Runnable action) {
        boolean hovered = lastMouseX >= x && lastMouseX < x + size && lastMouseY >= y && lastMouseY < y + size;
        fillRounded(x, y, size, size, (int) (5 * s), withAlpha(hovered ? PANEL_LIGHT : 0x101824, alpha * (hovered ? 0.95F : 0.55F)));
        glyph.draw(x, y, size, withAlpha(hovered ? TEXT : TEXT_DIM, alpha));
        hit(x, y, size, size, action, tooltip);
    }

    private void onTab(String tab) {
        net.minecraft.client.mod.ModSounds.click(this.mc);
        if ("Play".equals(tab)) {
            this.activeTab = "Play";
        } else if ("Wardrobe".equals(tab)) {
            this.activeTab = "Play";
            this.mc.displayGuiScreen(new GuiScreenEditProfile(this));
        } else if ("Social".equals(tab)) {
            this.activeTab = "Play";
            this.mc.displayGuiScreen(new GuiSocialInfoScreen("Updraft Social",
                    "Chat with friends on " + DISCORD_TEXT + "\nPress Enter on the main menu for social shortcuts.", this));
        } else {
            this.activeTab = tab;
        }
    }

    private void renderTabOverlay(float alpha) {
        int w = (int) (460 * s);
        int h = (int) (220 * s);
        int x = (this.width - w) / 2;
        int y = (this.topBarH + this.height - bottomH()) / 2 - h / 2;
        renderPanel(x, y, w, h, (int) (10 * s), 0.0F, alpha * 0.96F, false);
        drawScaledString(this.activeTab.toUpperCase(), x + (int) (20 * s), y + (int) (18 * s), 1.8F * s, withAlpha(MINT, alpha), false, true);

        String line1;
        String line2;
        if ("Marketplace".equals(this.activeTab)) {
            line1 = "Updraft Marketplace";
            line2 = "Community content and cosmetic drops are coming soon.";
        } else if ("Stats".equals(this.activeTab)) {
            line1 = serverState == 1 ? ("Updraft Network: " + serverOnline + " / " + serverMax + " online") : "Updraft Statistics";
            line2 = "Join " + DISCORD_TEXT + " for events, stats and announcements.";
        } else {
            line1 = updateAvailable ? "An Updraft update is available!" : "Updraft " + EaglercraftVersion.projectForkVersion;
            line2 = "Follow " + DISCORD_TEXT + " for the latest news and release notes.";
        }
        drawScaledString(line1, x + (int) (20 * s), y + (int) (62 * s), 1.3F * s, withAlpha(TEXT, alpha), false, false);
        drawScaledString(line2, x + (int) (20 * s), y + (int) (86 * s), 1.0F * s, withAlpha(TEXT_DIM, alpha), false, false);

        int bw = (int) (150 * s);
        int bh = (int) (30 * s);
        int bx = x + (int) (20 * s);
        int by = y + h - bh - (int) (20 * s);
        fillRounded(bx, by, bw, bh, (int) (6 * s), withAlpha(BLUE, alpha));
        drawCenteredScaled("Back to Play", bx + bw / 2, by + (bh - (int) (8 * s)) / 2, 1.1F * s, withAlpha(TEXT, alpha), false);
        hit(bx, by, bw, bh, () -> onTab("Play"), "Play");
    }

    // ---------------------------------------------------------------------
    // Bottom-left dock
    // ---------------------------------------------------------------------

    private void renderBottomLeft(float alpha, int mx, int my) {
        int x = this.pad;
        int w = Math.min((int) (300 * s), this.width * 2 / 5 - this.pad);
        if (w < 140) return;
        int y = this.height - this.pad;
        int gap = Math.max(3, (int) (6 * s));

        // Small buttons row: notification badge, background/gallery, mute.
        int smallH = (int) (26 * s);
        y -= smallH;
        int smallW = (int) (40 * s);
        for (int i = 0; i < 3; i++) {
            int bx = x + i * (smallW + gap);
            boolean hover = mx >= bx && mx < bx + smallW && my >= y && my < y + smallH;
            fillRounded(bx, y, smallW, smallH, (int) (5 * s), withAlpha(hover ? PANEL_LIGHT : PANEL, alpha * 0.88F));
            Glyph g = i == 0 ? Glyph.BELL : (i == 1 ? Glyph.IMAGE : (muted ? Glyph.MUTED : Glyph.SOUND));
            g.draw(bx + (smallW - 10) / 2, y + (smallH - 10) / 2, 10, withAlpha(hover ? TEXT : TEXT_DIM, alpha));
            if (i == 0 && notificationCount > 0) {
                fillRounded(bx + smallW - 12, y - 3, 12, 12, 6, withAlpha(BLUE, alpha));
                drawCenteredScaled(String.valueOf(notificationCount), bx + smallW - 6, y - 1, 0.85F, withAlpha(TEXT, alpha), false);
            }
            final int idx = i;
            hit(bx, y, smallW, smallH, () -> {
                if (idx == 0) { notificationCount = 0; showToast("No pending notifications."); }
                else if (idx == 1) { this.mc.displayGuiScreen(new ModsScreen(this)); }
                else { muted = !muted; showToast(muted ? "Audio muted" : "Audio unmuted"); }
            }, i == 0 ? "Notifications" : (i == 1 ? "Backgrounds & Mods" : (muted ? "Unmute" : "Mute")));
        }

        // Profile card: head, name, add-friend icon.
        y -= gap;
        int cardH = (int) (44 * s);
        int cardY = y - cardH;
        renderPanel(x, cardY, w, cardH, (int) (7 * s), 0.0F, alpha * 0.9F, false);
        int head = cardH - 10;
        GlStateManager.enableBlend();
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, alpha);
        this.mc.getTextureManager().bindTexture(EaglerProfile.getActiveSkinResourceLocation());
        blit(x + 5, cardY + 5, head, head, 8.0F, 8.0F, 8, 8, 64, 64);
        blit(x + 5, cardY + 5, head, head, 40.0F, 8.0F, 8, 8, 64, 64);
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
        drawScaledString(EaglerProfile.getName(), x + head + 12, cardY + (cardH - (int) (9 * s)) / 2 - 1,
                1.1F * s, withAlpha(TEXT, alpha), false, true);
        int addX = x + w - smallH + 2;
        int addY = cardY + (cardH - (smallH - 4)) / 2;
        fillRounded(addX, addY, smallH - 4, smallH - 4, 4, withAlpha(PANEL_LIGHT, alpha));
        AbstractGui.fill(addX + (smallH - 4) / 2 - 1, addY + 4, addX + (smallH - 4) / 2 + 1, addY + smallH - 8, withAlpha(TEXT, alpha));
        AbstractGui.fill(addX + 4, addY + (smallH - 4) / 2 - 1, addX + smallH - 8, addY + (smallH - 4) / 2 + 1, withAlpha(TEXT, alpha));
        hit(addX, addY, smallH - 4, smallH - 4, () -> EagRuntime.openLink(DISCORD_URL), "Add friend on Discord");
        hit(x, cardY, w - smallH, cardH, () -> this.mc.displayGuiScreen(new GuiScreenEditProfile(this)), "Edit profile");
        y = cardY;

        // Social shortcut line.
        y -= gap;
        int shortcutH = (int) (20 * s);
        int shortcutY = y - shortcutH;
        drawScaledString("Press Enter to open Social", x + (int) (4 * s), shortcutY + (shortcutH - (int) (8 * s)) / 2,
                        0.95F * s, withAlpha(TEXT_DIM, alpha), false, false);
        hit(x, shortcutY, w, shortcutH, () -> onTab("Social"), "Open Social");
        y = shortcutY;

        // Media player card.
        y -= gap;
        int mediaH = (int) (50 * s);
        int mediaY = y - mediaH;
        renderPanel(x, mediaY, w, mediaH, (int) (7 * s), 0.0F, alpha * 0.9F, false);
        String title = mediaPlaying ? "Playing ambience" : "Nothing playing";
        String sub = mediaPlaying ? "Updraft Radio" : "Play something in another app";
        drawScaledString(title, x + (int) (10 * s), mediaY + (int) (7 * s), 1.1F * s, withAlpha(TEXT, alpha), false, true);
        drawScaledString(sub, x + (int) (10 * s), mediaY + (int) (21 * s), 0.9F * s, withAlpha(TEXT_DIM, alpha), false, false);
        int barY = mediaY + mediaH - (int) (8 * s);
        AbstractGui.fill(x + (int) (10 * s), barY, x + w - (int) (10 * s), barY + 2, withAlpha(0x334155, alpha));
        AbstractGui.fill(x + (int) (10 * s), barY, x + (int) (10 * s) + (int) ((w - 20 * s) * (mediaPlaying ? 0.35F : 0.0F)), barY + 2, withAlpha(MINT, alpha));
        int ctrlX = x + w - (int) (62 * s);
        Glyph.PREV.draw(ctrlX, mediaY + (int) (14 * s), 12, withAlpha(TEXT_DIM, alpha));
        Glyph.PLAY.draw(ctrlX + (int) (16 * s), mediaY + (int) (14 * s), 12, withAlpha(TEXT, alpha));
        Glyph.NEXT.draw(ctrlX + (int) (32 * s), mediaY + (int) (14 * s), 12, withAlpha(TEXT_DIM, alpha));
        hit(ctrlX, mediaY + (int) (10 * s), (int) (48 * s), (int) (24 * s),
                () -> { mediaPlaying = !mediaPlaying; showToast(mediaPlaying ? "Now playing ambience" : "Playback paused"); }, "Media controls");
    }

    // ---------------------------------------------------------------------
    // Bottom-right dock
    // ---------------------------------------------------------------------

    private void renderBottomRight(float alpha, int mx, int my) {
        int w = Math.min((int) (300 * s), this.width * 2 / 5 - this.pad);
        if (w < 140) return;
        int x = this.width - this.pad - w;
        int y = this.height - this.pad;
        int gap = Math.max(3, (int) (6 * s));

        // Footer: "0 saved" + "All servers →".
        int footH = (int) (16 * s);
        y -= footH;
        drawScaledString("0 saved", x + (int) (2 * s), y, 0.9F * s, withAlpha(TEXT_DIM, alpha), false, false);
        String all = "All servers \u2192";
        int allW = stringW(all, 0.9F * s, false);
        int allX = x + w - allW - (int) (2 * s);
        drawScaledString(all, allX, y, 0.9F * s, withAlpha(MINT, alpha), false, false);
        hit(allX - 4, y - 2, allW + 8, footH + 4, () -> this.mc.displayGuiScreen(new MultiplayerScreen(this)), "All servers");
        y -= gap;

        // Large blue action button.
        int actionH = (int) (38 * s);
        int actionY = y - actionH;
        boolean aHover = mx >= x && mx < x + w && my >= actionY && my < actionY + actionH;
        fillRounded(x, actionY, w, actionH, (int) (7 * s), withAlpha(aHover ? 0x4260FF : BLUE, alpha));
        drawCenteredScaled(multiplayerMode ? "Choose a server" : "Play Singleplayer",
                x + w / 2, actionY + (actionH - (int) (9 * s)) / 2, 1.35F * s, withAlpha(TEXT, alpha), true);
        hit(x, actionY, w, actionH, () -> {
            if (multiplayerMode) this.mc.displayGuiScreen(new MultiplayerScreen(this));
            else this.mc.displayGuiScreen(new WorldSelectionScreen(this));
        }, multiplayerMode ? "Choose a server" : "Play Singleplayer");
        y = actionY;

        // Server card.
        y -= gap;
        int cardH = (int) (78 * s);
        int cardY = y - cardH;
        renderPanel(x, cardY, w, cardH, (int) (7 * s), 0.0F, alpha * 0.9F, false);
        drawScaledString("Updraft Network", x + (int) (12 * s), cardY + (int) (10 * s), 1.15F * s, withAlpha(TEXT, alpha), false, true);
        String status = serverState == 1 ? (serverOnline + " / " + serverMax + " online" + (serverPing >= 0 ? " \u2022 " + serverPing + " ms" : ""))
                : (serverState == 2 ? "Server offline" : "You have no servers yet");
        drawScaledString(status, x + (int) (12 * s), cardY + (int) (28 * s), 0.95F * s,
                withAlpha(serverState == 2 ? 0xF0A0A0 : TEXT_DIM, alpha), false, false);
        int addW = (int) (100 * s);
        int addH = (int) (22 * s);
        int addX = x + w - addW - (int) (10 * s);
        int addY = cardY + cardH - addH - (int) (10 * s);
        fillRounded(addX, addY, addW, addH, (int) (4 * s), withAlpha(PANEL_LIGHT, alpha));
        drawCenteredScaled("Add server", addX + addW / 2, addY + (addH - (int) (8 * s)) / 2, 1.0F * s, withAlpha(TEXT, alpha), false);
        hit(addX, addY, addW, addH, () -> this.mc.displayGuiScreen(new MultiplayerScreen(this)), "Add server");
        y = cardY;

        // Singleplayer / Multiplayer switch.
        y -= gap;
        int swH = (int) (26 * s);
        int swY = y - swH;
        renderPanel(x, swY, w, swH, (int) (6 * s), 0.0F, alpha * 0.85F, false);
        int half = w / 2;
        if (multiplayerMode) {
            fillRounded(x + half, swY + 2, half - 2, swH - 4, (int) (4 * s), withAlpha(BLUE, alpha * 0.85F));
        } else {
            fillRounded(x + 2, swY + 2, half - 2, swH - 4, (int) (4 * s), withAlpha(BLUE, alpha * 0.85F));
        }
        drawCenteredScaled("Singleplayer", x + half / 2, swY + (swH - (int) (8 * s)) / 2, 1.0F * s,
                withAlpha(TEXT, alpha), multiplayerMode);
        drawCenteredScaled("Multiplayer", x + half + half / 2, swY + (swH - (int) (8 * s)) / 2, 1.0F * s,
                withAlpha(TEXT, alpha), !multiplayerMode);
        hit(x, swY, half, swH, () -> multiplayerMode = false, "Singleplayer");
        hit(x + half, swY, half, swH, () -> multiplayerMode = true, "Multiplayer");
    }

    // ---------------------------------------------------------------------
    // Main render & input
    // ---------------------------------------------------------------------

    public void render(int mx, int my, float partialTicks) {
        this.lastMouseX = mx;
        this.lastMouseY = my;
        this.hits.clear();
        GlStateManager.enableAlphaTest();
        GlStateManager.enableBlend();

        if (this.firstRenderTime == 0L && this.showFadeInAnimation) {
            this.firstRenderTime = net.minecraft.util.Util.milliTime();
        }
        float f = this.showFadeInAnimation ? (float) (net.minecraft.util.Util.milliTime() - this.firstRenderTime) / 1000.0F : 1.0F;
        float bgFade = MathHelper.clamp(f, 0.0F, 1.0F);
        this.renderBackground(partialTicks, bgFade, mx, my);

        float f1 = this.showFadeInAnimation ? MathHelper.clamp(f - 1.0F, 0.0F, 1.0F) : 1.0F;
        int l = MathHelper.ceil(f1 * 255.0F) << 24;
        if ((l & -67108864) != 0) {
            if ("Play".equals(this.activeTab)) {
                this.renderCenterScene(f1, mx, my);
                this.renderBottomLeft(f1, mx, my);
                this.renderBottomRight(f1, mx, my);
            } else {
                this.renderTabOverlay(f1);
            }
            this.renderTopBar(f1, mx, my);

            if (this.openGLWarning1 != null) {
                this.openGLWarning1.render(l);
            }
            for (Widget widget : this.buttons) {
                widget.setAlpha(f1);
            }
            if (this.updateOverlay != null) {
                this.updateOverlay.render(mx, my, partialTicks);
            }
            super.render(mx, my, partialTicks);

            HitBox hover = hoveredHit(mx, my);
            if (hover != null) {
                Mouse.showCursor(EnumCursorType.HAND);
                if (hover.tooltip != null) {
                    int tw = this.font.getStringWidth(hover.tooltip) + 12;
                    int tx = MathHelper.clamp(mx + 10, 2, this.width - tw - 2);
                    int ty = MathHelper.clamp(my - 20, 2, this.height - 18);
                    fillRounded(tx, ty, tw, 16, 2, withAlpha(0x0A111C, f1 * 0.94F));
                    drawScaledString(hover.tooltip, tx + 6, ty + 4, 1.0F, withAlpha(TEXT, f1), false, false);
                }
            }
            if (this.toast != null && net.minecraft.util.Util.milliTime() < this.toastUntil) {
                int tw = this.font.getStringWidth(this.toast) + 24;
                int tx = (this.width - tw) / 2;
                int ty = this.topBarH + (int) (12 * s);
                fillRounded(tx, ty, tw, 24, (int) (5 * s), withAlpha(0x0A111C, f1 * 0.94F));
                fillRounded(tx, ty, 3, 24, 1, withAlpha(MINT, f1));
                drawCenteredScaled(this.toast, this.width / 2, ty + 8, 1.0F, withAlpha(TEXT, f1), false);
            }
        }
    }

    public boolean mouseClicked(double clickX, double clickY, int button) {
        if (button == 0) {
            HitBox hit = hoveredHit((int) clickX, (int) clickY);
            if (hit != null && hit.action != null) {
                net.minecraft.client.mod.ModSounds.click(this.mc);
                hit.action.run();
                return true;
            }
        }
        if (super.mouseClicked(clickX, clickY, button)) {
            return true;
        }
        return this.openGLWarning1 != null && this.openGLWarning1.mouseClicked(clickX, clickY);
    }

    public boolean keyTyped(char typedChar, int keyCode) {
        if (keyCode == 28 && "Play".equals(this.activeTab)) { // Enter
            onTab("Social");
            return true;
        }
        return super.keyTyped(typedChar, keyCode);
    }

    public void removed() {

    }

    // ---------------------------------------------------------------------
    // Pixel glyphs for the top bar and dock icons (16x16)
    // ---------------------------------------------------------------------

    enum Glyph {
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
        BELL(
                "................",
                ".......##.......",
                "......####......",
                ".....######.....",
                "....########....",
                "....########....",
                "...##########...",
                "...##########...",
                "...##########...",
                "..############..",
                "..############..",
                "................",
                ".......##.......",
                "......####......",
                "................",
                "................"),
        SLIDERS(
                "................",
                "..##............",
                "..##............",
                "..##........##..",
                "..##........##..",
                "............##..",
                "....####....##..",
                "....####........",
                "................",
                "........####....",
                "........####....",
                "..##....####....",
                "..##............",
                "..##............",
                "................",
                "................"),
        GEAR(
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
        MORE(
                "................",
                "................",
                "................",
                "................",
                "................",
                "................",
                "................",
                "..##..##..##....",
                "..##..##..##....",
                "..##..##..##....",
                "................",
                "................",
                "................",
                "................",
                "................",
                "................"),
        FULLSCREEN(
                "................",
                "..############..",
                "..##........##..",
                "..##.######.##..",
                "..##.#....#.##..",
                "..##.#....#.##..",
                "..##.#....#.##..",
                "..##.#....#.##..",
                "..##.#....#.##..",
                "..##.######.##..",
                "..##........##..",
                "..############..",
                "................",
                "................",
                "................",
                "................"),
        CLOSE(
                "................",
                "................",
                "..##........##..",
                "...##......##...",
                "....##....##....",
                ".....##..##.....",
                "......####......",
                ".......##.......",
                "......####......",
                ".....##..##.....",
                "....##....##....",
                "...##......##...",
                "..##........##..",
                "................",
                "................",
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
        PREV(
                "................",
                "................",
                "..##............",
                "..####..........",
                "..######........",
                "..########......",
                "..##########....",
                "..############..",
                "..##########....",
                "..########......",
                "..######........",
                "..####..........",
                "..##............",
                "................",
                "................",
                "................"),
        NEXT(
                "................",
                "................",
                "............##..",
                "..........####..",
                "........######..",
                "......########..",
                "....##########..",
                "..############..",
                "....##########..",
                "......########..",
                "........######..",
                "..........####..",
                "............##..",
                "................",
                "................",
                "................"),
        IMAGE(
                "................",
                ".##############.",
                ".##..........##.",
                ".##...####...##.",
                ".##..######..##.",
                ".##..######..##.",
                ".##...####...##.",
                ".##..........##.",
                ".##..##...##..##",
                ".##.####.####.##",
                ".##..##...##..##",
                ".##..........##.",
                ".##############.",
                "................",
                "................",
                "................"),
        SOUND(
                "................",
                ".......##.......",
                "......###.......",
                ".....####...##..",
                "..#######..###..",
                "..########.####.",
                "..#############.",
                "..#############.",
                "..########.####.",
                "..#######..###..",
                ".....####...##..",
                "......###.......",
                ".......##.......",
                "................",
                "................",
                "................"),
        MUTED(
                "................",
                ".......##.......",
                "......###.......",
                ".....####...##..",
                "..#######....##.",
                "..########...##.",
                "..##############",
                "..##############",
                "..########...##.",
                "..#######....##.",
                ".....####...##..",
                "......###.......",
                ".......##.......",
                "................",
                "................",
                "................");

        private final String[] rows;
        Glyph(String... rows) { this.rows = rows; }

        void draw(int x, int y, int size, int color) {
            int step = Math.max(1, size / 16);
            int off = (size - step * 16) / 2;
            for (int row = 0; row < rows.length; row++) {
                String line = rows[row];
                for (int col = 0; col < line.length(); col++) {
                    if (line.charAt(col) == '#') {
                        AbstractGui.fill(x + off + col * step, y + off + row * step,
                                x + off + (col + 1) * step, y + off + (row + 1) * step, color);
                    }
                }
            }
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

        public boolean mouseClicked(double mouseX, double mouseY) {
            if (!StringUtils.isNullOrEmpty(this.onClickURL) && mouseX >= (double) this.left && mouseX <= (double) this.right && mouseY >= (double) this.top && mouseY <= (double) this.bottom) {
                MainMenuScreen.this.mc.displayGuiScreen(new ConfirmOpenLinkScreen((p_223421_1_) -> {
                    if (p_223421_1_) {
                        net.minecraft.util.Util.getOSType().openURI(this.onClickURL);
                    }
                    MainMenuScreen.this.mc.displayGuiScreen(MainMenuScreen.this);
                }, this.onClickURL, true));
                return true;
            }
            return false;
        }
    }
}
