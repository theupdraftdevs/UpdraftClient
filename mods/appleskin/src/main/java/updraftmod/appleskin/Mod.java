package updraftmod.appleskin;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.IngameGui;
import net.minecraft.client.mod.ClientMod;
import net.minecraft.client.mod.ClientModEvents;
import net.minecraft.client.mod.ModHud;
import net.minecraft.entity.player.PlayerEntity;

/**
 * AppleSkin port: shows the player's saturation next to the food level.
 *
 * The original draws an overlay on the hunger bar; this renderer exposes the
 * HUD as text, so it is shown as a compact line in the top-right panel.
 */
public final class Mod implements ClientMod {

    public void onInitializeClient() {
        ClientModEvents.registerHud("appleskin", new ClientModEvents.HudListener() {
            public void renderHud(Minecraft mc, IngameGui gui, float partialTicks, int width, int height) {
                PlayerEntity player = mc.player;
                if (player == null || mc.gameSettings.hideGUI || mc.gameSettings.showDebugInfo) {
                    return;
                }
                int food = player.getFoodStats().getFoodLevel();
                int saturation = Math.round(player.getFoodStats().getSaturationLevel());
                List<String> lines = new ArrayList<String>();
                lines.add("SAT " + saturation + " / " + food);
                ModHud.drawRight(mc, gui, lines);
            }
        });
    }

}
