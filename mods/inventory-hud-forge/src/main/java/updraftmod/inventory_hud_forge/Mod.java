package updraftmod.inventory_hud_forge;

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
 * Inventory HUD+ port: shows the ammo, throwable and held-item totals that
 * matter most in a fight.
 */
public final class Mod implements ClientMod {

    public void onInitializeClient() {
        ClientModEvents.registerHud("inventory-hud-forge", new ClientModEvents.HudListener() {
            public void renderHud(Minecraft mc, IngameGui gui, float partialTicks, int width, int height) {
                PlayerEntity player = mc.player;
                if (player == null || mc.gameSettings.hideGUI || mc.gameSettings.showDebugInfo) {
                    return;
                }
                List<String> lines = new ArrayList<String>();
                int arrows = ModHud.countAny(player, Items.ARROW, Items.SPECTRAL_ARROW, Items.TIPPED_ARROW);
                if (arrows > 0) {
                    lines.add("ARROWS " + arrows);
                }
                int pearls = ModHud.count(player, Items.ENDER_PEARL);
                if (pearls > 0) {
                    lines.add("PEARLS " + pearls);
                }
                int bottles = ModHud.count(player, Items.EXPERIENCE_BOTTLE);
                if (bottles > 0) {
                    lines.add("XP BOTTLES " + bottles);
                }
                String held = ModHud.heldItem(player);
                if (!held.isEmpty()) {
                    lines.add(held);
                }
                ModHud.drawRight(mc, gui, lines);
            }
        });
    }

}
