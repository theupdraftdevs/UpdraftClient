package net.minecraft.client.gui.screen;

import net.minecraft.client.gui.theme.ClientTheme;
import net.minecraft.client.gui.theme.LoadingBackground;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.text.StringTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Updraft client settings entry screen.
 *
 * Keeps the existing HUD layout and theme controls while removing the
 * experimental mod-manager UI.
 */
@OnlyIn(Dist.CLIENT)
public class ModsScreen extends Screen {

    private static final int PANEL_WIDTH = 420;
    private static final int PANEL_HEIGHT = 210;

    private final Screen lastScreen;
    private int panelLeft;
    private int panelTop;
    private int panelRight;
    private int panelBottom;

    public ModsScreen(Screen lastScreen) {
        super(new StringTextComponent("Updraft Settings"));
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

        this.addButton(new Button(centerX - 120, this.panelTop + 92, 116, 26,
                "HUD Layout", button -> this.mc.displayGuiScreen(new HudLayoutScreen(this))));

        this.addButton(new Button(centerX + 4, this.panelTop + 92, 116, 26,
                "Theme: " + ClientTheme.currentTheme, button -> this.cycleTheme(button)));

        this.addButton(new Button(centerX - 120, this.panelTop + 132, 240, 24,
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

        int headerBottom = this.panelTop + 46;
        this.fill(this.panelLeft + 1, this.panelTop + 1, this.panelRight - 1, headerBottom, 0xB3121B22);
        this.fill(this.panelLeft + 1, headerBottom, this.panelRight - 1, headerBottom + 1, 0xFF22333D);
        this.fill(this.panelLeft + 1, this.panelTop + 1, this.panelLeft + 4, headerBottom, ClientTheme.ACCENT);

        int textX = this.panelLeft + 20;
        this.font.drawStringWithShadow("UPDRAFT SETTINGS", (float) textX, (float) (this.panelTop + 14), 0xFFFFFFFF);
        this.font.drawStringWithShadow("Client appearance and layout", (float) textX, (float) (this.panelTop + 28), 0xFF8CE6D2);
        this.drawCenteredString(this.font, "Customize your HUD layout and client theme.",
                this.width / 2, this.panelTop + 66, 0xFFB9C8D2);
        this.fill(this.panelLeft + 20, this.panelTop + 82, this.panelRight - 20, this.panelTop + 83, 0xFF1B2A34);
        this.drawCenteredString(this.font, "Settings are saved locally in your options.",
                this.width / 2, this.panelBottom - 18, 0xFF6F8494);

        super.render(mouseX, mouseY, partialTicks);
    }
}
