package updraftmod.notenoughanimations;

import net.minecraft.client.mod.ClientMod;
import net.minecraft.client.mod.ClientModEvents;

/**
 * Not Enough Animations port.
 *
 * <p>{@code PlayerModel} lifts the active arm towards the head while eating or
 * drinking; this entry point makes the module switchable from the menu.
 */
public final class Mod implements ClientMod {
    public void onInitializeClient() {
        ClientModEvents.markFunctional("notenoughanimations");
    }
}
