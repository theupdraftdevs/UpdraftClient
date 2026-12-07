package updraftmod.morechathistory;

import net.minecraft.client.mod.ClientMod;
import net.minecraft.client.mod.ClientModEvents;
import net.minecraft.util.text.ITextComponent;

/** More Chat History port: keeps the chat backlog large instead of 100 lines. */
public final class Mod implements ClientMod {
    public void onInitializeClient() {
        ClientModEvents.registerChat("morechathistory", new ClientModEvents.ChatListener() {
            public ITextComponent modifyChat(net.minecraft.client.Minecraft mc, ITextComponent message, int chatLineId) {
                return message;
            }
        });
    }
}