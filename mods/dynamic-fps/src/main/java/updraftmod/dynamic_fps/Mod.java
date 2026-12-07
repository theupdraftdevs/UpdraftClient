package updraftmod.dynamic_fps;

import net.minecraft.client.Minecraft;
import net.minecraft.client.mod.ClientMod;
import net.minecraft.client.mod.ClientModEvents;

/**
 * Dynamic FPS port: while the window is unfocused, clamp the framerate to
 * {@link #UNFOCUSED_LIMIT}. It only changes the window's active limit, never
 * the saved max-fps option, and restores the option the moment focus returns.
 */
public final class Mod implements ClientMod {

    private static final int UNFOCUSED_LIMIT = 30;

    public void onInitializeClient() {
        ClientModEvents.registerTick("dynamic-fps", new ClientModEvents.TickListener() {
            private int applied = -1;

            public void onClientTick(Minecraft mc) {
                int configured = mc.gameSettings.framerateLimit;
                int target = mc.isGameFocused() ? configured : Math.min(configured, UNFOCUSED_LIMIT);
                if (this.applied != target) {
                    mc.mainWindow.setFramerateLimit(target);
                    this.applied = target;
                }
            }
        });
    }

}
