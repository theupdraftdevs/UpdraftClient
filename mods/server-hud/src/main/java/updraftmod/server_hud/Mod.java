package updraftmod.server_hud;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.IngameGui;
import net.minecraft.client.mod.ClientMod;
import net.minecraft.client.mod.ClientModEvents;
import net.minecraft.client.mod.ModHud;
import net.minecraft.client.multiplayer.ServerData;

/**
 * Server HUD: the current server, latency and online player count.
 *
 * <p>Useful on large practice servers where the tab list is the only other place
 * to check whether a lag spike is local or the whole server.
 */
public final class Mod implements ClientMod {

    public void onInitializeClient() {
        ClientModEvents.registerHud("server-hud", new ClientModEvents.HudListener() {
            public void renderHud(Minecraft mc, IngameGui gui, float partialTicks, int width, int height) {
                if (mc.player == null || mc.gameSettings.hideGUI || mc.gameSettings.showDebugInfo) {
                    return;
                }

                ServerData data = mc.getCurrentServerData();
                String server = data != null && data.serverName != null && !data.serverName.isEmpty()
                        ? data.serverName
                        : (mc.isSingleplayer() ? "SINGLEPLAYER" : null);
                if (server == null) {
                    return;
                }

                List<String> lines = new ArrayList<String>();
                lines.add("SERVER " + server);

                int ping = ModHud.ping(mc);
                int online = mc.getConnection() == null ? 0 : mc.getConnection().getPlayerInfoMap().size();
                StringBuilder status = new StringBuilder();
                if (ping >= 0) {
                    status.append("PING ").append(ping).append("MS");
                }
                if (online > 0) {
                    if (status.length() > 0) {
                        status.append("  ");
                    }
                    status.append("ONLINE ").append(online);
                }
                if (status.length() > 0) {
                    lines.add(status.toString());
                }
                ModHud.drawRight(mc, gui, lines);
            }
        });
    }

}
