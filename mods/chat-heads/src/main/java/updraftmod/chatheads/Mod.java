package updraftmod.chatheads;

import net.minecraft.client.mod.ClientMod;
import net.minecraft.client.mod.ClientModEvents;

/** Enables the Chat Heads-style renderer implemented directly in NewChatGui. */
public final class Mod implements ClientMod {
    @Override
    public void onInitializeClient() {
        ClientModEvents.markFunctional("chat-heads");
    }
}
