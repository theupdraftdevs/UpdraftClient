package net.minecraft.client.mod;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.IngameGui;
import net.minecraft.client.mod.ClientModRegistry;
import net.minecraft.client.waypoint.Waypoint;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

/**
 * HUD listeners for the classic built-in readouts.
 *
 * <p>These features are part of {@link net.minecraft.client.GameSettings} rather
 * than {@code mods/}, but they still render through the normal listener stack so
 * they line up with the ported HUD mods instead of drawing over them.
 */
public final class BuiltinHud {

    private BuiltinHud() {
    }

    public static void init() {
        ClientModEvents.registerHud("updraft.classic-armor-hud", new ClientModEvents.HudListener() {
            public void renderHud(Minecraft mc, IngameGui gui, float partialTicks, int width, int height) {
                PlayerEntity player = mc.player;
                if (!mc.gameSettings.modArmorHud || player == null || mc.gameSettings.hideGUI || mc.gameSettings.showDebugInfo) {
                    return;
                }
                // uku's Armor HUD draws the same information; never show both.
                if (ClientModRegistry.isEnabled("ukus-armor-hud")) {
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

        ClientModEvents.registerHud("updraft.classic-totem-counter", new ClientModEvents.HudListener() {
            public void renderHud(Minecraft mc, IngameGui gui, float partialTicks, int width, int height) {
                PlayerEntity player = mc.player;
                if (!mc.gameSettings.modTotemCounter || player == null || mc.gameSettings.hideGUI || mc.gameSettings.showDebugInfo) {
                    return;
                }
                if (ClientModRegistry.isEnabled("totemcounter")) {
                    return;
                }
                int totems = ModHud.count(player, Items.TOTEM_OF_UNDYING);
                if (totems > 0) {
                    List<String> lines = new ArrayList<String>();
                    lines.add("TOTEMS " + totems);
                    ModHud.drawRight(mc, gui, lines);
                }
            }
        });

        ClientModEvents.registerHud("updraft.shield-status", new ClientModEvents.HudListener() {
            public void renderHud(Minecraft mc, IngameGui gui, float partialTicks, int width, int height) {
                PlayerEntity player = mc.player;
                if (!mc.gameSettings.modShieldStatus || player == null || mc.gameSettings.hideGUI || mc.gameSettings.showDebugInfo) {
                    return;
                }
                ItemStack shield = findShield(player);
                if (shield.isEmpty()) {
                    return;
                }
                String line = ModHud.durability(shield);
                if (player.isActiveItemStackBlocking()) {
                    line += " BLOCKING";
                } else if (player.getCooldownTracker().getCooldown(Items.SHIELD, partialTicks) > 0.0F) {
                    line += " COOLDOWN";
                }
                List<String> lines = new ArrayList<String>();
                lines.add(line);
                ModHud.drawRight(mc, gui, lines);
            }
        });

        ClientModEvents.registerHud("updraft.waypoints", new ClientModEvents.HudListener() {
            public void renderHud(Minecraft mc, IngameGui gui, float partialTicks, int width, int height) {
                PlayerEntity player = mc.player;
                if (!mc.gameSettings.modWaypoints || player == null || mc.gameSettings.hideGUI || mc.gameSettings.showDebugInfo) {
                    return;
                }
                int dimension = player.world.dimension.getType().getId();
                List<String> lines = new ArrayList<String>();
                for (Waypoint waypoint : mc.getWaypointManager().getWaypoints(dimension)) {
                    double dx = (double) waypoint.x + 0.5D - player.posX;
                    double dy = (double) waypoint.y + 0.5D - player.posY;
                    double dz = (double) waypoint.z + 0.5D - player.posZ;
                    int distance = (int) Math.sqrt(dx * dx + dy * dy + dz * dz);
                    lines.add(waypoint.name + " " + waypoint.x + ", " + waypoint.y + ", " + waypoint.z
                            + " (" + distance + "m)");
                }
                ModHud.drawRight(mc, gui, lines);
            }
        });
    }

    private static ItemStack findShield(PlayerEntity player) {
        for (ItemStack stack : player.inventory.offHandInventory) {
            if (stack.getItem() == Items.SHIELD) {
                return stack;
            }
        }
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack.getItem() == Items.SHIELD) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

}
