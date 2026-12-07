package net.minecraft.client.gui.screen;

import net.lax1dude.eaglercraft.internal.ModRuntimeHooks;
import net.minecraft.client.gui.theme.ClientTheme;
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

    private static final int PANEL_WIDTH = 360;
    private static final int PANEL_HEIGHT = 212;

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

        this.addButton(new Button(centerX - 105, this.panelTop + 116, 210, 24,
                "Open Mod Manager", button -> ModRuntimeHooks.openModMenu()));

        this.addButton(new Button(centerX - 105, this.panelTop + 148, 102, 20,
                "HUD Layout", button -> this.mc.displayGuiScreen(new HudLayoutScreen(this))));

        this.addButton(new Button(centerX + 3, this.panelTop + 148, 102, 20,
                "Theme: " + ClientTheme.currentTheme, button -> this.cycleTheme(button)));

        this.addButton(new Button(centerX - 105, this.panelTop + 176, 210, 20,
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
        this.renderBackground();

        this.fill(this.panelLeft, this.panelTop, this.panelRight, this.panelBottom, 0xE9101722);
        this.fill(this.panelLeft, this.panelTop, this.panelRight, this.panelTop + 38, 0xFF172536);

        this.drawCenteredString(this.font, "UPDRAFT MODS", this.width / 2, this.panelTop + 13, 0xFFFFFFFF);
        this.drawCenteredString(this.font, "Inspect compatible Java mod JARs",
                this.width / 2, this.panelTop + 55, 0xFF8CE6D2);
        this.drawCenteredString(this.font, "Archives are saved in this browser.",
                this.width / 2, this.panelTop + 75, 0xFF9AAFC0);
        this.drawCenteredString(this.font, "Execution and Minecraft API support are still in development.",
                this.width / 2, this.panelTop + 91, 0xFFE0B36B);

        super.render(mouseX, mouseY, partialTicks);
    }
}
