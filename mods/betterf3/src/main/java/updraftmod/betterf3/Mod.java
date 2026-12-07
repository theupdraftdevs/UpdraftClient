package updraftmod.betterf3;

import net.minecraft.client.mod.ClientMod;
import net.minecraft.client.mod.ClientModEvents;

/**
 * BetterF3 port: {@code DebugOverlayGui} drops the blank spacer and the help
 * footer when this module is enabled.
 */
public final class Mod implements ClientMod {
    public void onInitializeClient() {
        ClientModEvents.markFunctional("betterf3");
    }
}
