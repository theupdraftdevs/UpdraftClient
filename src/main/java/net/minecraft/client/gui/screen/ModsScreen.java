package net.minecraft.client.gui.screen;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.GameSettings;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.text.StringTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Client-side mod toggles. These are ports of common Fabric/QoL mods into the
 * client itself, so no Fabric loader or external mod jars are involved.
 */
@OnlyIn(Dist.CLIENT)
public class ModsScreen extends Screen {
    private final Screen lastScreen;
    private final GameSettings settings;

    public ModsScreen(Screen lastScreen, GameSettings settings) {
        super(new StringTextComponent("Client Mods"));
        this.lastScreen = lastScreen;
        this.settings = settings;
    }

    protected void init() {
        int index = 0;
        this.addToggle(index++, "Fullbright", () -> this.settings.modFullbright, value -> this.settings.modFullbright = value);
        this.addToggle(index++, "No Damage Tint", () -> this.settings.modNoDamageTint, value -> this.settings.modNoDamageTint = value);
        this.addToggle(index++, "No Death Animation", () -> this.settings.modNoDeathAnimation, value -> this.settings.modNoDeathAnimation = value);
        this.addToggle(index++, "Armor HUD", () -> this.settings.modArmorHud, value -> this.settings.modArmorHud = value);
        this.addToggle(index++, "Totem Counter", () -> this.settings.modTotemCounter, value -> this.settings.modTotemCounter = value);
        this.addToggle(index++, "Shield Status", () -> this.settings.modShieldStatus, value -> this.settings.modShieldStatus = value);
        this.addToggle(index++, "Custom Crosshair", () -> this.settings.modCustomCrosshair, value -> this.settings.modCustomCrosshair = value);
        this.addToggle(index++, "Combat Hitboxes", () -> this.settings.modCombatHitboxes, value -> this.settings.modCombatHitboxes = value);
        this.addToggle(index++, "Freelook", () -> this.settings.modFreelook, value -> this.settings.modFreelook = value);
        this.addToggle(index++, "Low Fire", () -> this.settings.modLowFire, value -> this.settings.modLowFire = value);
        this.addToggle(index++, "Low Shield", () -> this.settings.modLowShield, value -> this.settings.modLowShield = value);
        this.addToggle(index, "Waypoints", () -> this.settings.modWaypoints, value -> this.settings.modWaypoints = value);

        this.addButton(new Button(this.width / 2 - 100, this.height / 6 + 144, 98, 20, "Done", button -> {
            this.mc.displayGuiScreen(this.lastScreen);
        }));
        this.addButton(new Button(this.width / 2 + 2, this.height / 6 + 144, 98, 20, "Clear Waypoints", button -> {
            this.mc.getWaypointManager().clear();
            button.setMessage("Cleared");
        }));
    }

    private void addToggle(int index, String label, BooleanSupplier getter, Consumer<Boolean> setter) {
        int x = this.width / 2 - 155 + index % 2 * 160;
        int y = this.height / 6 + 24 * (index / 2);
        this.addButton(new Button(x, y, 150, 20, this.describe(label, getter.getAsBoolean()), button -> {
            boolean value = !getter.getAsBoolean();
            setter.accept(value);
            button.setMessage(this.describe(label, value));
        }));
    }

    private String describe(String label, boolean enabled) {
        return label + ": " + (enabled ? "ON" : "OFF");
    }

    public void removed() {
        this.settings.saveOptions();
    }

    public void render(int mouseX, int mouseY, float partialTicks) {
        this.renderBackground();
        this.drawCenteredString(this.font, this.title.getFormattedText(), this.width / 2, 20, 16777215);
        super.render(mouseX, mouseY, partialTicks);
    }
}
