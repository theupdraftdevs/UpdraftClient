package updraftmod.whoami;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.IngameGui;
import net.minecraft.client.mod.ClientMod;
import net.minecraft.client.mod.ClientModEvents;
import net.minecraft.client.mod.ModHud;

/**
 * Who am I? port: keeps the local username visible on screen, useful when
 * hiding the player list or in screenshots.
 */
public final class Mod implements ClientMod {

    public void onInitializeClient() {
        ClientModEvents.registerHud("whoami", new ClientModEvents.HudListener() {
            public void renderHud(Minecraft mc, IngameGui gui, float partialTicks, int width, int height) {
                if (mc.player == null || mc.gameSettings.hideGUI || mc.gameSettings.showDebugInfo) {
                    return;
                }
                String username = mc.getSession() == null ? null : mc.getSession().getUsername();
                if (username == null || username.isEmpty()) {
                    return;
                }
                List<String> lines = new ArrayList<String>();
                lines.add("YOU " + username);
                ModHud.drawRight(mc, gui, lines);
            }
        });
    }

}
