package updraftmod.enchantment_descriptions;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.mod.ClientMod;
import net.minecraft.client.mod.ClientModEvents;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextFormatting;

/** Enchantment Descriptions port: appends a short description per enchantment. */
public final class Mod implements ClientMod {

    private static final Map<String, String> DESCRIPTIONS = new HashMap<String, String>();

    static {
        DESCRIPTIONS.put("enchantment.minecraft.sharpness", "Increases melee damage.");
        DESCRIPTIONS.put("enchantment.minecraft.smite", "Increases damage to undead mobs.");
        DESCRIPTIONS.put("enchantment.minecraft.bane_of_arthropods", "Increases damage to arthropods.");
        DESCRIPTIONS.put("enchantment.minecraft.knockback", "Increases knockback.");
        DESCRIPTIONS.put("enchantment.minecraft.fire_aspect", "Sets the target on fire.");
        DESCRIPTIONS.put("enchantment.minecraft.looting", "Increases mob loot drops.");
        DESCRIPTIONS.put("enchantment.minecraft.sweeping", "Increases sweeping attack damage.");
        DESCRIPTIONS.put("enchantment.minecraft.efficiency", "Increases mining speed.");
        DESCRIPTIONS.put("enchantment.minecraft.silk_touch", "Mined blocks drop themselves.");
        DESCRIPTIONS.put("enchantment.minecraft.fortune", "Increases block drops.");
        DESCRIPTIONS.put("enchantment.minecraft.unbreaking", "Increases item durability.");
        DESCRIPTIONS.put("enchantment.minecraft.mending", "Repairs the item with XP.");
        DESCRIPTIONS.put("enchantment.minecraft.power", "Increases arrow damage.");
        DESCRIPTIONS.put("enchantment.minecraft.punch", "Increases arrow knockback.");
        DESCRIPTIONS.put("enchantment.minecraft.flame", "Arrows set targets on fire.");
        DESCRIPTIONS.put("enchantment.minecraft.infinity", "Consumes no arrows.");
        DESCRIPTIONS.put("enchantment.minecraft.protection", "Reduces most damage.");
        DESCRIPTIONS.put("enchantment.minecraft.fire_protection", "Reduces fire damage.");
        DESCRIPTIONS.put("enchantment.minecraft.blast_protection", "Reduces explosion damage.");
        DESCRIPTIONS.put("enchantment.minecraft.projectile_protection", "Reduces projectile damage.");
        DESCRIPTIONS.put("enchantment.minecraft.feather_falling", "Reduces fall damage.");
        DESCRIPTIONS.put("enchantment.minecraft.respiration", "Extends underwater breathing.");
        DESCRIPTIONS.put("enchantment.minecraft.aqua_affinity", "Increases underwater mining speed.");
        DESCRIPTIONS.put("enchantment.minecraft.thorns", "Damages attackers.");
        DESCRIPTIONS.put("enchantment.minecraft.depth_strider", "Increases underwater movement speed.");
        DESCRIPTIONS.put("enchantment.minecraft.frost_walker", "Freezes water beneath you.");
        DESCRIPTIONS.put("enchantment.minecraft.soul_speed", "Increases soul sand speed.");
        DESCRIPTIONS.put("enchantment.minecraft.swift_sneak", "Increases sneaking speed.");
        DESCRIPTIONS.put("enchantment.minecraft.luck_of_the_sea", "Increases fishing luck.");
        DESCRIPTIONS.put("enchantment.minecraft.lure", "Decreases fishing wait time.");
        DESCRIPTIONS.put("enchantment.minecraft.multishot", "Fires multiple arrows.");
        DESCRIPTIONS.put("enchantment.minecraft.quick_charge", "Decreases crossbow reload time.");
        DESCRIPTIONS.put("enchantment.minecraft.piercing", "Arrows pierce entities.");
        DESCRIPTIONS.put("enchantment.minecraft.riptide", "Trident launches you.");
        DESCRIPTIONS.put("enchantment.minecraft.loyalty", "Trident returns to you.");
        DESCRIPTIONS.put("enchantment.minecraft.channeling", "Trident summons lightning.");
        DESCRIPTIONS.put("enchantment.minecraft.impaling", "Increases damage to aquatic mobs.");
    }

    public void onInitializeClient() {
        ClientModEvents.registerTooltip("enchantment-descriptions", new ClientModEvents.TooltipListener() {
            public void modifyTooltip(ItemStack stack, java.util.List<String> lines, boolean advanced) {
                if (stack == null || stack.isEmpty()) {
                    return;
                }
                Map<Enchantment, Integer> enchants = EnchantmentHelper.getEnchantments(stack);
                if (enchants == null || enchants.isEmpty()) {
                    return;
                }
                for (Map.Entry<Enchantment, Integer> entry : enchants.entrySet()) {
                    String key = entry.getKey().getName();
                    String desc = DESCRIPTIONS.get(key);
                    if (desc != null) {
                        lines.add(TextFormatting.DARK_GRAY + "  " + desc);
                    }
                }
            }
        });
    }
}