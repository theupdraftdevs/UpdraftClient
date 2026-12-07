package updraftmod.skinlayers3d;

import net.minecraft.client.mod.ClientMod;
import net.minecraft.client.mod.ClientModEvents;

/**
 * 3D Skin Layers port.
 *
 * <p>The renderer already builds the outer skin as inflated boxes; this module
 * switches that thick shell on and off from {@code PlayerRenderer}.
 */
public final class Mod implements ClientMod {
    public void onInitializeClient() {
        ClientModEvents.markFunctional("3d-skin-layers");
    }
}
