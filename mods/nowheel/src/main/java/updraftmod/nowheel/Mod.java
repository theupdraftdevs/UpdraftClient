package updraftmod.nowheel;

import net.minecraft.client.Minecraft;
import net.minecraft.client.mod.ClientMod;
import net.minecraft.client.mod.ClientModEvents;

/**
 * NoWheel port: while enabled, scrolling no longer changes the selected hotbar
 * slot. Handy when a stray wheel tick would swap away from a sword or potion in
 * the middle of a fight. The scroll event is only consumed when the module is
 * on, so switching it off restores normal vanilla behaviour immediately.
 */
public final class Mod implements ClientMod {

    public void onInitializeClient() {
        ClientModEvents.registerScroll("nowheel", new ClientModEvents.ScrollListener() {
            public boolean onMouseScroll(Minecraft mc, double amount) {
                return mc.player != null && mc.currentScreen == null;
            }
        });
    }

}
