package updraftmod.potioncounter;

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
 * PotionCounter port: shows how many drinkable, splash and lingering potions
 * are in the player's inventory.
 */
public final class Mod implements ClientMod {

    public void onInitializeClient() {
        ClientModEvents.registerHud("potioncounter", new ClientModEvents.HudListener() {
            public void renderHud(Minecraft mc, IngameGui gui, float partialTicks, int width, int height) {
                PlayerEntity player = mc.player;
                if (player == null || mc.gameSettings.hideGUI || mc.gameSettings.showDebugInfo) {
                    return;
                }
                int count = ModHud.countAny(player, Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION);
                if (count <= 0) {
                    return;
                }
                List<String> lines = new ArrayList<String>();
                lines.add("POTS " + count);
                ModHud.drawRight(mc, gui, lines);
            }
        });
    }

}
