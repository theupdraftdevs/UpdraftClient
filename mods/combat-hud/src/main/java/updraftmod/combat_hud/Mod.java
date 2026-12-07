package updraftmod.combat_hud;

import java.util.ArrayList;
import java.util.List;

import net.lax1dude.eaglercraft.HString;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.IngameGui;
import net.minecraft.client.mod.ClientMod;
import net.minecraft.client.mod.ClientModEvents;
import net.minecraft.client.mod.ModHud;
import net.minecraft.entity.Entity;
import net.minecraft.util.Util;

/**
 * Combat HUD: combo count, last hit reach and target name.
 *
 * <p>The combo resets after two seconds without a hit or when the player takes
 * damage, which matches how most PvP clients define a streak.
 */
public final class Mod implements ClientMod {

    private static final long COMBO_TIMEOUT_MS = 2000L;
    private static final long DISPLAY_TIME_MS = 3000L;

    private int combo;
    private long lastHitTime;
    private double lastReach;
    private String lastTarget = "";

    public void onInitializeClient() {
        ClientModEvents.registerAttack("combat-hud", new ClientModEvents.AttackListener() {
            public void onAttack(Minecraft mc, Entity target, double distance) {
                if (target == null) {
                    return;
                }
                long now = Util.milliTime();
                if (Mod.this.combo > 0 && now - Mod.this.lastHitTime <= COMBO_TIMEOUT_MS) {
                    ++Mod.this.combo;
                } else {
                    Mod.this.combo = 1;
                }
                Mod.this.lastHitTime = now;
                Mod.this.lastReach = distance;
                Mod.this.lastTarget = target.getName().getString();
            }
        });

        ClientModEvents.registerHud("combat-hud", new ClientModEvents.HudListener() {
            private int lastHurtTime;

            public void renderHud(Minecraft mc, IngameGui gui, float partialTicks, int width, int height) {
                if (mc.player == null || mc.gameSettings.hideGUI || mc.gameSettings.showDebugInfo) {
                    return;
                }
                if (mc.player.hurtTime > 0 && this.lastHurtTime == 0) {
                    Mod.this.combo = 0;
                }
                this.lastHurtTime = mc.player.hurtTime;

                long now = Util.milliTime();
                if (Mod.this.combo <= 0) {
                    return;
                }
                if (now - Mod.this.lastHitTime > DISPLAY_TIME_MS) {
                    if (now - Mod.this.lastHitTime > COMBO_TIMEOUT_MS) {
                        Mod.this.combo = 0;
                    }
                    return;
                }

                List<String> lines = new ArrayList<String>();
                lines.add("COMBO " + Mod.this.combo);
                lines.add("REACH " + HString.format("%.2f", Mod.this.lastReach));
                if (!Mod.this.lastTarget.isEmpty()) {
                    lines.add(Mod.this.lastTarget);
                }
                ModHud.drawRight(mc, gui, lines);
            }
        });
    }

}
