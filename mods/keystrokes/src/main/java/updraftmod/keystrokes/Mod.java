package updraftmod.keystrokes;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.IngameGui;
import net.minecraft.client.mod.ClientMod;
import net.minecraft.client.mod.ClientModEvents;
import net.minecraft.client.mod.ModHud;
import net.minecraft.util.Util;

/**
 * Keystrokes overlay: shows WASD and the two mouse buttons, with a live
 * clicks-per-second count for each button.
 *
 * <p>The original Keystrokes mod is usually the first thing players install on
 * a PvP client, because it makes click timing visible without opening a menu.
 */
public final class Mod implements ClientMod {

    private static final int WINDOW_MS = 1000;
    private static final int KEY = 16;
    private static final int GAP = 3;

    private final List<Long> leftClicks = new ArrayList<Long>();
    private final List<Long> rightClicks = new ArrayList<Long>();
    private boolean lastLeft;
    private boolean lastRight;

    public void onInitializeClient() {
        ClientModEvents.registerHud("keystrokes", new ClientModEvents.HudListener() {
            public void renderHud(Minecraft mc, IngameGui gui, float partialTicks, int width, int height) {
                if (mc.player == null || mc.gameSettings.hideGUI || mc.gameSettings.showDebugInfo
                        || mc.mouseHelper == null) {
                    return;
                }

                long now = Util.milliTime();
                boolean left = mc.mouseHelper.isLeftDown();
                boolean right = mc.mouseHelper.isRightDown();
                if (left && !Mod.this.lastLeft) {
                    Mod.this.leftClicks.add(Long.valueOf(now));
                }
                if (right && !Mod.this.lastRight) {
                    Mod.this.rightClicks.add(Long.valueOf(now));
                }
                Mod.this.lastLeft = left;
                Mod.this.lastRight = right;

                prune(Mod.this.leftClicks, now);
                prune(Mod.this.rightClicks, now);

                FontRenderer font = gui.getFontRenderer();
                if (font == null) {
                    return;
                }

                int rowWidth = KEY * 3 + GAP * 2;
                int panelWidth = rowWidth + 8;
                int panelHeight = KEY * 2 + GAP * 2 + 8;
                int x = 4;
                int y = height - panelHeight - 28;
                ModHud.drawPanel(gui, x, y, panelWidth, panelHeight);

                int rowY = y + 4;
                int wX = x + 4 + KEY + GAP;
                ModHud.drawKey(gui, font, wX, rowY, KEY, KEY, "W", mc.gameSettings.keyBindForward.isKeyDown());
                rowY += KEY + GAP;

                ModHud.drawKey(gui, font, x + 4, rowY, KEY, KEY, "A", mc.gameSettings.keyBindLeft.isKeyDown());
                ModHud.drawKey(gui, font, x + 4 + KEY + GAP, rowY, KEY, KEY, "S", mc.gameSettings.keyBindBack.isKeyDown());
                ModHud.drawKey(gui, font, x + 4 + (KEY + GAP) * 2, rowY, KEY, KEY, "D", mc.gameSettings.keyBindRight.isKeyDown());
                rowY += KEY + GAP;

                int mouseWidth = (rowWidth - 2) / 2;
                ModHud.drawKey(gui, font, x + 4, rowY, mouseWidth, KEY,
                        "LMB " + Mod.this.leftClicks.size(), left);
                ModHud.drawKey(gui, font, x + 4 + mouseWidth + 2, rowY, mouseWidth, KEY,
                        "RMB " + Mod.this.rightClicks.size(), right);
            }
        });
    }

    private static void prune(List<Long> clicks, long now) {
        while (!clicks.isEmpty() && now - clicks.get(0).longValue() > WINDOW_MS) {
            clicks.remove(0);
        }
    }

}
