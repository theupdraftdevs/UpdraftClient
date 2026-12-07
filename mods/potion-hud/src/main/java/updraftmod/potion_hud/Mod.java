package updraftmod.potion_hud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.IngameGui;
import net.minecraft.client.mod.ClientMod;
import net.minecraft.client.mod.ClientModEvents;
import net.minecraft.client.mod.ModHud;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.potion.EffectInstance;

/**
 * Potion HUD: lists active effects with their amplifier and remaining time.
 *
 * <p>Vanilla only shows potion icons at the top-right and hides the duration
 * until the inventory is opened. This puts the full list on the left, below
 * the client info panel, so a player can see when speed or strength runs out.
 */
public final class Mod implements ClientMod {

    private static final int MAX_LINES = 10;

    public void onInitializeClient() {
        ClientModEvents.registerHud("potion-hud", new ClientModEvents.HudListener() {
            public void renderHud(Minecraft mc, IngameGui gui, float partialTicks, int width, int height) {
                PlayerEntity player = mc.player;
                if (player == null || mc.gameSettings.hideGUI || mc.gameSettings.showDebugInfo) {
                    return;
                }
                if (player.getActivePotionEffects().isEmpty()) {
                    return;
                }

                List<EffectInstance> effects = new ArrayList<EffectInstance>(player.getActivePotionEffects());
                Collections.sort(effects);

                List<String> lines = new ArrayList<String>();
                for (int i = 0; i < effects.size() && lines.size() < MAX_LINES; ++i) {
                    EffectInstance effect = effects.get(i);
                    if (effect.getDuration() <= 0) {
                        continue;
                    }
                    String name = effect.getPotion().getDisplayName().getString();
                    int amplifier = effect.getAmplifier();
                    if (amplifier > 0) {
                        name = name + " " + roman(amplifier + 1);
                    }
                    lines.add(name + "  " + ModHud.formatClock(effect.getDuration()));
                }
                if (effects.size() > MAX_LINES) {
                    lines.add("+" + (effects.size() - MAX_LINES) + " more");
                }
                ModHud.drawLeft(mc, gui, lines);
            }
        });
    }

    private static String roman(int value) {
        switch (value) {
            case 1:
                return "I";
            case 2:
                return "II";
            case 3:
                return "III";
            case 4:
                return "IV";
            case 5:
                return "V";
            case 6:
                return "VI";
            case 7:
                return "VII";
            case 8:
                return "VIII";
            case 9:
                return "IX";
            case 10:
                return "X";
            default:
                return Integer.toString(value);
        }
    }

}
