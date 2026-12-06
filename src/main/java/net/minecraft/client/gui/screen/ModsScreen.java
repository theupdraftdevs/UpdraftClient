package net.minecraft.client.gui.screen;

import net.lax1dude.eaglercraft.internal.ModRuntimeHooks;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.text.StringTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Entry screen for Updraft's browser-backed mod manager.
 *
 * The list of installed mods is read from persistent browser storage by the
 * runtime menu. There is intentionally no built-in catalogue of fake modules.
 */
@OnlyIn(Dist.CLIENT)
public class ModsScreen extends Screen {

    private final Screen lastScreen;

    public ModsScreen(Screen lastScreen) {
        super(new StringTextComponent("Updraft Mods"));
        this.lastScreen = lastScreen;
    }

    @Override
    protected void init() {
        this.buttons.clear();
        this.children.clear();

        this.addButton(new Button(this.width / 2 - 105, this.height / 2 + 8, 210, 24,
                "Open Mod Manager", button -> ModRuntimeHooks.openModMenu()));

        this.addButton(new Button(this.width / 2 - 105, this.height / 2 + 40, 210, 20,
                "Done", button -> this.mc.displayGuiScreen(this.lastScreen)));
    }

    @Override
    public void render(int mouseX, int mouseY, float partialTicks) {
        this.renderBackground();

        int left = this.width / 2 - 180;
        int right = this.width / 2 + 180;
        int top = this.height / 2 - 82;
        int bottom = this.height / 2 + 76;

        this.fill(left, top, right, bottom, 0xE9101722);
        this.fill(left, top, right, top + 38, 0xFF172536);

        this.drawCenteredString(this.font, "UPDRAFT MODS", this.width / 2, top + 13, 0xFFFFFFFF);
        this.drawCenteredString(this.font, "Install and manage your own Fabric mod JARs",
                this.width / 2, top + 55, 0xFF8CE6D2);
        this.drawCenteredString(this.font, "Installed archives are saved in this browser.",
                this.width / 2, top + 75, 0xFF9AAFC0);
        this.drawCenteredString(this.font, "Mod code loading is not available yet.",
                this.width / 2, top + 91, 0xFFE0B36B);

        super.render(mouseX, mouseY, partialTicks);
    }
}
