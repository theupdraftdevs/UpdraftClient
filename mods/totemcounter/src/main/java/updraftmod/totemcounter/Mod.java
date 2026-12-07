package updraftmod.totemcounter;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.IngameGui;
import net.minecraft.client.mod.ClientMod;
import net.minecraft.client.mod.ClientModEvents;
import net.minecraft.client.mod.ModHud;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;

/**
 * TotemCounter port: counts Totems of Undying in the main and off-hand slots.
 */
public final class Mod implements ClientMod {

    public void onInitializeClient() {
        ClientModEvents.registerHud("totemcounter", new ClientModEvents.HudListener() {
            public void renderHud(Minecraft mc, IngameGui gui, float partialTicks, int width, int height) {
                PlayerEntity player = mc.player;
                if (player == null || mc.gameSettings.hideGUI || mc.gameSettings.showDebugInfo) {
                    return;
                }
                int totems = ModHud.count(player, Items.TOTEM_OF_UNDYING);
                if (totems <= 0) {
                    return;
                }
                List<String> lines = new ArrayList<String>();
                lines.add("TOTEMS " + totems);
                ModHud.drawRight(mc, gui, lines);
            }
        });
    }

}
