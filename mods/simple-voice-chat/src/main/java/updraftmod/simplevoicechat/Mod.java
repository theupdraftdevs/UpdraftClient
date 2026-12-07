package updraftmod.simplevoicechat;

import net.minecraft.client.mod.ClientMod;
import net.minecraft.client.mod.ClientModEvents;

/**
 * Simple Voice Chat port.
 *
 * <p>Eaglercraft already ships the WebRTC voice client and its speaking
 * overlay. This module controls whether that overlay is drawn.
 */
public final class Mod implements ClientMod {
    public void onInitializeClient() {
        ClientModEvents.markFunctional("simple-voice-chat");
    }
}
