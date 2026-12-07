package updraftmod.numeral_ping;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.IngameGui;
import net.minecraft.client.mod.ClientMod;
import net.minecraft.client.mod.ClientModEvents;
import net.minecraft.client.mod.ModHud;

/**
 * Numeral Ping port: adds the numeric latency next to the connection bars.
 */
public final class Mod implements ClientMod {

    public void onInitializeClient() {
        ClientModEvents.registerHud("numeral-ping", new ClientModEvents.HudListener() {
            public void renderHud(Minecraft mc, IngameGui gui, float partialTicks, int width, int height) {
                if (mc.player == null || mc.gameSettings.hideGUI || mc.gameSettings.showDebugInfo) {
                    return;
                }
                int ping = ModHud.ping(mc);
                if (ping < 0) {
                    return;
                }
                List<String> lines = new ArrayList<String>();
                lines.add("PING " + ping + "MS");
                ModHud.drawRight(mc, gui, lines);
            }
        });
    }

}
