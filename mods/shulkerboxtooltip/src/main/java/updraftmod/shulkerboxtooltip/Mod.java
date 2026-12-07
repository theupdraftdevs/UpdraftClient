package updraftmod.shulkerboxtooltip;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.client.mod.ClientMod;
import net.minecraft.client.mod.ClientModEvents;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.inventory.ItemStackHelper;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.NonNullList;
import net.minecraft.util.text.TextFormatting;

/**
 * ShulkerBoxTooltip port: lists the contents of a shulker box in its tooltip.
 *
 * <p>The contents live in the {@code BlockEntityTag.Items} NBT list on the
 * item stack, so no container or world access is needed. Grouping identical
 * displays keeps the tooltip short even for a full box.
 */
public final class Mod implements ClientMod {

    private static final int MAX_LINES = 7;
    private static final int BOX_SIZE = 27;

    public void onInitializeClient() {
        ClientModEvents.registerTooltip("shulkerboxtooltip", new ClientModEvents.TooltipListener() {
            public void modifyTooltip(ItemStack stack, List<String> lines, boolean advanced) {
                if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof BlockItem)) {
                    return;
                }
                Block block = ((BlockItem) stack.getItem()).getBlock();
                if (!(block instanceof ShulkerBoxBlock)) {
                    return;
                }
                CompoundNBT tag = stack.getChildTag("BlockEntityTag");
                if (tag == null || !tag.contains("Items", 10)) {
                    return;
                }

                NonNullList<ItemStack> contents = NonNullList.withSize(BOX_SIZE, ItemStack.EMPTY);
                ItemStackHelper.loadAllItems(tag, contents);
                Map<String, Integer> grouped = new LinkedHashMap<String, Integer>();
                int slots = 0;
                for (ItemStack content : contents) {
                    if (content.isEmpty()) {
                        continue;
                    }
                    ++slots;
                    String name = content.getDisplayName().getString();
                    Integer previous = grouped.get(name);
                    grouped.put(name, previous == null ? content.getCount() : previous + content.getCount());
                }
                if (slots == 0) {
                    return;
                }

                lines.add(TextFormatting.GRAY + "Contents (" + slots + "/" + BOX_SIZE + "):");
                int shown = 0;
                for (Map.Entry<String, Integer> entry : grouped.entrySet()) {
                    if (shown >= MAX_LINES) {
                        break;
                    }
                    lines.add(TextFormatting.GRAY + "  " + entry.getValue() + "x " + entry.getKey());
                    ++shown;
                }
                if (grouped.size() > shown) {
                    lines.add(TextFormatting.DARK_GRAY + "  +" + (grouped.size() - shown) + " more");
                }
            }
        });
    }

}
