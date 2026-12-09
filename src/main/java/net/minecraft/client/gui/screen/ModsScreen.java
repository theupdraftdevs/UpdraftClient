package net.minecraft.client.gui.screen;

import net.lax1dude.eaglercraft.internal.ModRuntimeHooks;
import net.minecraft.client.gui.theme.ClientTheme;
import net.minecraft.client.gui.theme.LoadingBackground;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.text.StringTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Entry screen for Updraft's browser-backed mod manager.
 *
 * The list of installed mods is read from persistent browser storage by the
 * runtime menu. There is intentionally no built-in catalogue of fake modules.
 * Client-side display settings (HUD layout and theme) live here too so they
 * stay reachable from the mod menu shortcut.
 */
@OnlyIn(Dist.CLIENT)
public class ModsScreen extends Screen {

    private static final int PANEL_WIDTH = 420;
    private static final int PANEL_HEIGHT = 250;

    private final Screen lastScreen;

    private int panelLeft;
    private int panelTop;
    private int panelRight;
    private int panelBottom;

    public ModsScreen(Screen lastScreen) {
        super(new StringTextComponent("Updraft Mods"));
        this.lastScreen = lastScreen;
    }

    @Override
    protected void init() {
        this.buttons.clear();
        this.children.clear();

        int centerX = this.width / 2;
        this.panelLeft = centerX - PANEL_WIDTH / 2;
        this.panelRight = centerX + PANEL_WIDTH / 2;
        this.panelTop = Math.max(8, this.height / 2 - PANEL_HEIGHT / 2);
        this.panelBottom = this.panelTop + PANEL_HEIGHT;

        this.addButton(new Button(centerX - 120, this.panelTop + 128, 240, 26,
                "Open Mod Manager", button -> ModRuntimeHooks.openModMenu()));

        this.addButton(new Button(centerX - 120, this.panelTop + 162, 116, 22,
                "HUD Layout", button -> this.mc.displayGuiScreen(new HudLayoutScreen(this))));

        this.addButton(new Button(centerX + 4, this.panelTop + 162, 116, 22,
                "Theme: " + ClientTheme.currentTheme, button -> this.cycleTheme(button)));

        this.addButton(new Button(centerX - 120, this.panelTop + 194, 240, 22,
                "Done", button -> this.mc.displayGuiScreen(this.lastScreen)));
    }

    private void cycleTheme(Button button) {
        String[] themes = ClientTheme.themeNames();
        int index = this.mc.gameSettings.modMenuThemeIndex;
        if (index < 0 || index >= themes.length) {
            index = 0;
        }
        index = (index + 1) % themes.length;
        this.mc.gameSettings.modMenuThemeIndex = index;
        ClientTheme.applyTheme(themes[index]);
        this.mc.gameSettings.saveOptions();
        button.setMessage("Theme: " + themes[index]);
    }

    @Override
    public void render(int mouseX, int mouseY, float partialTicks) {
        LoadingBackground.renderBlurredCover(this.width, this.height, 1.0F);

        ClientTheme.renderPanel(this.panelLeft, this.panelTop, PANEL_WIDTH, PANEL_HEIGHT);

        // header band
        int headerBottom = this.panelTop + 46;
        this.fill(this.panelLeft + 1, this.panelTop + 1, this.panelRight - 1, headerBottom, 0xB3121B22);
        this.fill(this.panelLeft + 1, headerBottom, this.panelRight - 1, headerBottom + 1, 0xFF22333D);
        this.fill(this.panelLeft + 1, this.panelTop + 1, this.panelLeft + 4, headerBottom, ClientTheme.ACCENT);

        int textX = this.panelLeft + 20;
        this.font.drawStringWithShadow("UPDRAFT MODS", (float) textX, (float) (this.panelTop + 14), 0xFFFFFFFF);
        this.font.drawStringWithShadow("Browser mod manager", (float) textX, (float) (this.panelTop + 28),
                0xFF8CE6D2);

        // feature chips
        int chipY = this.panelTop + 58;
        int chipX = textX;
        chipX = this.drawChip(chipX, chipY, "Browser storage") + 6;
        chipX = this.drawChip(chipX, chipY, "Fabric JARs") + 6;
        this.drawChip(chipX, chipY, "Sandbox runner");

        this.drawCenteredString(this.font, "Install Fabric JARs and run their entrypoints in a sandbox.",
                this.width / 2, this.panelTop + 84, 0xFFB9C8D2);
        this.drawCenteredString(this.font, "Live Minecraft objects and full Mixin coverage are still in development.",
                this.width / 2, this.panelTop + 98, 0xFFE0B36B);

        // small divider above the action row
        this.fill(this.panelLeft + 20, this.panelTop + 118, this.panelRight - 20, this.panelTop + 119, 0xFF1B2A34);

        this.drawCenteredString(this.font, "Mods are saved locally in this browser - nothing is uploaded.",
                this.width / 2, this.panelBottom - 22, 0xFF6F8494);

        super.render(mouseX, mouseY, partialTicks);
    }

    /** Draws a small frosted pill chip and returns its right edge. */
    private int drawChip(int x, int y, String label) {
        int width = this.font.getStringWidth(label) + 14;
        int height = 16;
        this.fill(x, y, x + width, y + height, 0xAA0E161D);
        this.fill(x, y, x + width, y + 1, 0x6635EFCB);
        this.fill(x, y, x + 1, y + height, 0x6635EFCB);
        this.fill(x + width - 1, y, x + width, y + height, 0x6635EFCB);
        this.fill(x, y + height - 1, x + width, y + height, 0x6635EFCB);
        this.font.drawStringWithShadow(label, (float) (x + 7), (float) (y + 4), 0xFFB9C8D2);
        return x + width;
    }
}
