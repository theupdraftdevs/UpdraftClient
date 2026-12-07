package updraftmod.iris;

import net.minecraft.client.mod.ClientMod;
import net.minecraft.client.mod.ClientModEvents;

/**
 * Iris port.
 *
 * <p>This client already has a deferred shader pipeline and a shader settings
 * screen. The module gates access to that screen and its key binding, so
 * turning Iris off leaves the world on the vanilla renderer.
 */
public final class Mod implements ClientMod {
    public void onInitializeClient() {
        ClientModEvents.markFunctional("iris");
    }
}
