package updraftmod.morechathistory;

import net.minecraft.client.mod.ClientMod;
import net.minecraft.client.mod.ClientModEvents;

/** Enables the larger chat history implemented directly in NewChatGui. */
public final class Mod implements ClientMod {
    @Override
    public void onInitializeClient() {
        ClientModEvents.markFunctional("morechathistory");
    }
}
