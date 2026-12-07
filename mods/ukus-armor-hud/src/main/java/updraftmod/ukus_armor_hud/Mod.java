package updraftmod.ukus_armor_hud;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.IngameGui;
import net.minecraft.client.mod.ClientMod;
import net.minecraft.client.mod.ClientModEvents;
import net.minecraft.client.mod.ModHud;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;

/**
 * uku's Armor HUD port: lists each worn armor piece with its remaining
 * durability as a percentage.
 */
public final class Mod implements ClientMod {

    public void onInitializeClient() {
        ClientModEvents.registerHud("ukus-armor-hud", new ClientModEvents.HudListener() {
            public void renderHud(Minecraft mc, IngameGui gui, float partialTicks, int width, int height) {
                PlayerEntity player = mc.player;
                if (player == null || mc.gameSettings.hideGUI || mc.gameSettings.showDebugInfo) {
                    return;
                }
                List<String> lines = new ArrayList<String>();
                for (int slot = player.inventory.armorInventory.size() - 1; slot >= 0; --slot) {
                    ItemStack stack = player.inventory.armorInventory.get(slot);
                    if (!stack.isEmpty()) {
                        lines.add(ModHud.durability(stack));
                    }
                }
                ModHud.drawRight(mc, gui, lines);
            }
        });
    }

}
