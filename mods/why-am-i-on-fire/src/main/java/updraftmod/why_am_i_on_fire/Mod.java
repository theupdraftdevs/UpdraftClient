package updraftmod.why_am_i_on_fire;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.IngameGui;
import net.minecraft.client.mod.ClientMod;
import net.minecraft.client.mod.ClientModEvents;
import net.minecraft.client.mod.ModHud;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Why Am I on Fire? port: while the player is burning, prints the likely
 * cause (lava or the last damage source) so a surprise fire is explainable.
 */
public final class Mod implements ClientMod {

    public void onInitializeClient() {
        ClientModEvents.registerHud("why-am-i-on-fire", new ClientModEvents.HudListener() {
            public void renderHud(Minecraft mc, IngameGui gui, float partialTicks, int width, int height) {
                PlayerEntity player = mc.player;
                if (player == null || mc.gameSettings.hideGUI || mc.gameSettings.showDebugInfo) {
                    return;
                }
                String cause = ModHud.fireCause(player);
                if (cause == null || cause.isEmpty()) {
                    return;
                }
                List<String> lines = new ArrayList<String>();
                lines.add(cause);
                ModHud.drawRight(mc, gui, lines);
            }
        });
    }

}
