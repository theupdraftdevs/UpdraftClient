package updraftmod.chatheads;

import net.minecraft.client.mod.ClientMod;
import net.minecraft.client.mod.ClientModEvents;
import net.minecraft.util.text.ITextComponent;

/**
 * Chat Heads port.
 *
 * <p>The actual head is drawn by {@code NewChatGui}; registering the chat hook
 * here marks the module as functional and lets the normal enabled/disabled
 * switch control that renderer.
 */
public final class Mod implements ClientMod {
    public void onInitializeClient() {
        ClientModEvents.registerChat("chat-heads", new ClientModEvents.ChatListener() {
            public ITextComponent modifyChat(net.minecraft.client.Minecraft mc, ITextComponent message, int chatLineId) {
                return message;
            }
        });
    }
}
