package net.minecraft.client.mod;

import java.util.Calendar;

import net.minecraft.client.Minecraft;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;

/**
 * Chat formatting helpers that are built into the client.
 *
 * <p>This lives outside the {@code mods/} tree because the enabled state is a
 * {@link net.minecraft.client.GameSettings} field, but it still goes through the
 * normal listener stack so a future build-time mod can add its own chat prefix.
 */
public final class BuiltinChat {

    private BuiltinChat() {
    }

    public static void init() {
        ClientModEvents.registerChat("updraft.chat-timestamps", new ClientModEvents.ChatListener() {
            public ITextComponent modifyChat(Minecraft mc, ITextComponent message, int chatLineId) {
                if (!mc.gameSettings.modChatTimestamps || message == null) {
                    return message;
                }
                Calendar now = Calendar.getInstance();
                String stamp = String.format("%02d:%02d",
                        Integer.valueOf(now.get(Calendar.HOUR_OF_DAY)),
                        Integer.valueOf(now.get(Calendar.MINUTE)));
                StringTextComponent prefix = new StringTextComponent("[" + stamp + "] ");
                prefix.applyTextStyle(TextFormatting.GRAY);
                return prefix.appendSibling(message);
            }
        });
    }

}
