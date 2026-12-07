package net.minecraft.client.mod;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.IngameGui;
import net.minecraft.client.network.play.NetworkPlayerInfo;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * Small drawing and lookup helpers shared by the build-time client mods.
 *
 * <p>All HUD listeners share one vertical stack. {@link ClientModEvents} opens
 * the frame before the first listener runs, so two mods can never draw their
 * text on top of each other.
 *
 * <p>Font rendering batches itself, so every line can be drawn with
 * {@link FontRenderer#drawStringWithShadow} without opening a batch.
 */
public final class ModHud {

    public static final int LINE_HEIGHT = 10;
    public static final int PANEL_BG = 0xD80B141D;
    public static final int PANEL_BORDER = 0xFF203642;
    public static final int ACCENT = 0xFF4FD1B5;
    public static final int LABEL = 0xFF8FA6BA;
    public static final int TEXT = 0xFFE9F6F3;
    public static final int DIM = 0xFF5F7285;
    public static final int DANGER = 0xFFFF6B6B;
    public static final int WARN = 0xFFF9D267;

    public static final int ANCHOR_RIGHT = 0;
    public static final int ANCHOR_LEFT = 1;
    public static final int ANCHOR_TOP_LEFT = 2;
    public static final int ANCHOR_TOP_RIGHT = 3;
    public static final int ANCHOR_BOTTOM_LEFT = 4;
    public static final int ANCHOR_BOTTOM_RIGHT = 5;

    public static final String[] ANCHOR_NAMES = {
            "Hotbar right", "Left column", "Top left", "Top right", "Bottom left", "Bottom right"
    };

    private static int rightCursorBottom;
    private static int leftCursorTop;
    private static int topLeftCursor;
    private static int topRightCursor;
    private static int bottomLeftCursor;
    private static int bottomRightCursor;
    private static String currentModId;

    private ModHud() {
    }

    /** Called by the dispatcher before each listener so draw helpers can honour its anchor. */
    public static void setCurrentModule(String modId) {
        currentModId = modId;
    }

    public static String getCurrentModule() {
        return currentModId;
    }

    public static String getAnchorName(int anchor) {
        if (anchor < 0 || anchor >= ANCHOR_NAMES.length) {
            return ANCHOR_NAMES[ANCHOR_RIGHT];
        }
        return ANCHOR_NAMES[anchor];
    }

    public static String getAnchorLabel(int anchor) {
        return anchor < 0 ? "Auto" : getAnchorName(anchor);
    }

    private static int resolveAnchor(int fallback) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.gameSettings != null) {
            int configured = mc.gameSettings.getHudAnchor(currentModId);
            if (configured >= 0) {
                return configured;
            }
        }
        return fallback;
    }

    private static void drawForAnchor(Minecraft mc, IngameGui gui, java.util.List<String> lines, int anchor) {
        switch (anchor) {
            case ANCHOR_LEFT:
                drawLeftStack(mc, gui, lines);
                break;
            case ANCHOR_TOP_LEFT:
                drawTopLeftStack(mc, gui, lines);
                break;
            case ANCHOR_TOP_RIGHT:
                drawTopRightStack(mc, gui, lines);
                break;
            case ANCHOR_BOTTOM_LEFT:
                drawBottomLeftStack(mc, gui, lines);
                break;
            case ANCHOR_BOTTOM_RIGHT:
                drawBottomRightStack(mc, gui, lines);
                break;
            case ANCHOR_RIGHT:
            default:
                drawRightStack(mc, gui, lines);
                break;
        }
    }

    /** Resets the shared stack. Called once per HUD frame. */
    public static void beginFrame(Minecraft mc) {
        int w = mc.mainWindow.getScaledWidth();
        int h = mc.mainWindow.getScaledHeight();
        rightCursorBottom = h - 26;
        leftCursorTop = 76;
        topLeftCursor = 4;
        topRightCursor = 4;
        bottomLeftCursor = h - 26;
        bottomRightCursor = h - 26;
        currentModId = null;
    }

    /** Draws lines anchored to the top-left corner, stacking downward. */
    public static void drawTopLeft(Minecraft mc, IngameGui gui, java.util.List<String> lines) {
        drawForAnchor(mc, gui, lines, resolveAnchor(ANCHOR_TOP_LEFT));
    }

    /** Draws lines anchored to the top-right corner, stacking downward. */
    public static void drawTopRight(Minecraft mc, IngameGui gui, java.util.List<String> lines) {
        drawForAnchor(mc, gui, lines, resolveAnchor(ANCHOR_TOP_RIGHT));
    }

    /** Draws lines anchored to the bottom-left corner, stacking upward. */
    public static void drawBottomLeft(Minecraft mc, IngameGui gui, java.util.List<String> lines) {
        drawForAnchor(mc, gui, lines, resolveAnchor(ANCHOR_BOTTOM_LEFT));
    }

    /** Draws lines anchored to the bottom-right corner, stacking upward. */
    public static void drawBottomRight(Minecraft mc, IngameGui gui, java.util.List<String> lines) {
        drawForAnchor(mc, gui, lines, resolveAnchor(ANCHOR_BOTTOM_RIGHT));
    }

    /**
     * Draws the lines right-aligned beside the hotbar. The stack grows upwards.
     * The anchor can be changed from the HUD Layout screen.
     */
    public static void drawRight(Minecraft mc, IngameGui gui, List<String> lines) {
        drawForAnchor(mc, gui, lines, resolveAnchor(ANCHOR_RIGHT));
    }

    /**
     * Draws lines in the left column. Kept for mods that need a left-aligned list.
     */
    public static void drawLeft(Minecraft mc, IngameGui gui, List<String> lines) {
        drawForAnchor(mc, gui, lines, resolveAnchor(ANCHOR_LEFT));
    }

    private static void drawTopLeftStack(Minecraft mc, IngameGui gui, java.util.List<String> lines) {
        if (lines == null || lines.isEmpty()) return;
        FontRenderer font = gui.getFontRenderer();
        if (font == null) return;
        int y = topLeftCursor;
        for (String line : lines) {
            if (line != null && !line.isEmpty()) {
                font.drawStringWithShadow(line, 4.0F, (float) y, TEXT);
                y += LINE_HEIGHT;
            }
        }
        topLeftCursor = y + 2;
    }

    private static void drawTopRightStack(Minecraft mc, IngameGui gui, java.util.List<String> lines) {
        if (lines == null || lines.isEmpty()) return;
        FontRenderer font = gui.getFontRenderer();
        if (font == null) return;
        int right = mc.mainWindow.getScaledWidth() - 4;
        int y = topRightCursor;
        for (String line : lines) {
            if (line != null && !line.isEmpty()) {
                font.drawStringWithShadow(line, (float) (right - font.getStringWidth(line)), (float) y, TEXT);
                y += LINE_HEIGHT;
            }
        }
        topRightCursor = y + 2;
    }

    private static void drawBottomLeftStack(Minecraft mc, IngameGui gui, java.util.List<String> lines) {
        if (lines == null || lines.isEmpty()) return;
        FontRenderer font = gui.getFontRenderer();
        if (font == null) return;
        int total = lines.size() * LINE_HEIGHT;
        int y = bottomLeftCursor - total;
        for (String line : lines) {
            if (line != null && !line.isEmpty()) {
                font.drawStringWithShadow(line, 4.0F, (float) y, TEXT);
                y += LINE_HEIGHT;
            }
        }
        bottomLeftCursor -= total + 2;
    }

    private static void drawBottomRightStack(Minecraft mc, IngameGui gui, java.util.List<String> lines) {
        if (lines == null || lines.isEmpty()) return;
        FontRenderer font = gui.getFontRenderer();
        if (font == null) return;
        int right = mc.mainWindow.getScaledWidth() - 4;
        int total = lines.size() * LINE_HEIGHT;
        int y = bottomRightCursor - total;
        for (String line : lines) {
            if (line != null && !line.isEmpty()) {
                font.drawStringWithShadow(line, (float) (right - font.getStringWidth(line)), (float) y, TEXT);
                y += LINE_HEIGHT;
            }
        }
        bottomRightCursor -= total + 2;
    }

    private static void drawRightStack(Minecraft mc, IngameGui gui, List<String> lines) {
        if (lines == null || lines.isEmpty()) {
            return;
        }
        FontRenderer font = gui.getFontRenderer();
        if (font == null) {
            return;
        }
        int right = mc.mainWindow.getScaledWidth() - 4;
        int total = lines.size() * LINE_HEIGHT;
        int y = rightCursorBottom - total;
        for (int i = 0; i < lines.size(); ++i) {
            String line = lines.get(i);
            if (line != null && !line.isEmpty()) {
                font.drawStringWithShadow(line, (float) (right - font.getStringWidth(line)), (float) y, TEXT);
            }
            y += LINE_HEIGHT;
        }
        rightCursorBottom -= total;
    }

    private static void drawLeftStack(Minecraft mc, IngameGui gui, List<String> lines) {
        if (lines == null || lines.isEmpty()) {
            return;
        }
        FontRenderer font = gui.getFontRenderer();
        if (font == null) {
            return;
        }
        int x = 4;
        int y = leftCursorTop;
        for (int i = 0; i < lines.size(); ++i) {
            String line = lines.get(i);
            if (line != null && !line.isEmpty()) {
                font.drawStringWithShadow(line, (float) x, (float) y, TEXT);
            }
            y += LINE_HEIGHT;
        }
        leftCursorTop += lines.size() * LINE_HEIGHT + 2;
    }

    /** A themed HUD panel with a border and an accent lip. */
    public static void drawPanel(IngameGui gui, int x, int y, int width, int height) {
        if (width <= 0 || height <= 0) {
            return;
        }
        IngameGui.fill(x + 1, y + 2, x + width + 1, y + height + 2, 0x55000000);
        IngameGui.fill(x, y, x + width, y + height, PANEL_BORDER);
        IngameGui.fill(x + 1, y + 1, x + width - 1, y + height - 1, PANEL_BG);
        IngameGui.fill(x + 3, y + 1, x + width - 3, y + 2, ACCENT);
    }

    /** Draws a single key cap. Returns the width used so callers can lay out rows. */
    public static int drawKey(IngameGui gui, FontRenderer font, int x, int y, int width, int height,
                              String label, boolean pressed) {
        int fill = pressed ? 0xCC2E8E80 : 0xCC101A25;
        int border = pressed ? ACCENT : 0x6638C7AD;
        IngameGui.fill(x + 1, y + 2, x + width + 1, y + height + 2, 0x44000000);
        IngameGui.fill(x, y, x + width, y + height, border);
        IngameGui.fill(x + 1, y + 1, x + width - 1, y + height - 1, fill);
        int color = pressed ? 0xFF06231F : TEXT;
        font.drawStringWithShadow(label, (float) (x + (width - font.getStringWidth(label)) / 2),
                (float) (y + (height - 8) / 2), color);
        return width;
    }

    /** Total stack size of one item across the main and off-hand inventories. */
    public static int count(PlayerEntity player, Item item) {
        if (player == null) {
            return 0;
        }
        int total = 0;
        for (ItemStack stack : player.inventory.mainInventory) {
            if (!stack.isEmpty() && stack.getItem() == item) {
                total += stack.getCount();
            }
        }
        for (ItemStack stack : player.inventory.offHandInventory) {
            if (!stack.isEmpty() && stack.getItem() == item) {
                total += stack.getCount();
            }
        }
        return total;
    }

    /** Total stack size of several item types, e.g. every potion variant. */
    public static int countAny(PlayerEntity player, Item... items) {
        int total = 0;
        for (Item item : items) {
            total += count(player, item);
        }
        return total;
    }

    /**
     * Draws an item stack using the game's normal GUI item renderer, including
     * enchantment glint and the standard count/durability overlays.
     *
     * <p>Coordinates are in scaled GUI pixels, matching the HUD listener's
     * width and height arguments.
     */
    public static void drawItemStack(Minecraft mc, IngameGui gui, PlayerEntity player,
                                     ItemStack stack, int x, int y) {
        if (mc == null || gui == null || player == null || stack == null || stack.isEmpty()) {
            return;
        }
        mc.getItemRenderer().renderItemAndEffectIntoGUI(player, stack, x, y);
        mc.getItemRenderer().renderItemOverlays(gui.getFontRenderer(), stack, x, y);
    }

    /**
     * Draws equipped armor as compact item icons with colour-coded remaining
     * durability. The panel is positioned above the hotbar in the lower-right.
     */
    public static void drawArmorDurability(Minecraft mc, IngameGui gui, PlayerEntity player) {
        if (mc == null || gui == null || player == null || player.inventory == null) {
            return;
        }
        int equipped = 0;
        for (int i = player.inventory.armorInventory.size() - 1; i >= 0; --i) {
            ItemStack stack = player.inventory.armorInventory.get(i);
            if (stack != null && !stack.isEmpty()) {
                ++equipped;
            }
        }
        if (equipped == 0) {
            return;
        }

        FontRenderer font = gui.getFontRenderer();
        if (font == null) {
            return;
        }
        int width = mc.mainWindow.getScaledWidth();
        int height = mc.mainWindow.getScaledHeight();
        int panelWidth = 82;
        int panelHeight = equipped * 20;
        int anchor = resolveAnchor(ANCHOR_RIGHT);
        int panelX;
        int panelY;

        switch (anchor) {
            case ANCHOR_LEFT:
                panelX = 4;
                panelY = Math.max(4, (height - panelHeight) / 2);
                break;
            case ANCHOR_TOP_LEFT:
                panelX = 4;
                panelY = 8;
                break;
            case ANCHOR_TOP_RIGHT:
                panelX = width - panelWidth - 4;
                panelY = 8;
                break;
            case ANCHOR_BOTTOM_LEFT:
                panelX = 4;
                panelY = height - 28 - panelHeight;
                break;
            case ANCHOR_BOTTOM_RIGHT:
                panelX = width - panelWidth - 4;
                panelY = height - 28 - panelHeight;
                break;
            case ANCHOR_RIGHT:
            default:
                panelX = width - panelWidth - 4;
                panelY = height - 28 - panelHeight;
                break;
        }

        panelX = Math.max(2, Math.min(panelX, width - panelWidth - 2));
        panelY = Math.max(2, Math.min(panelY, height - panelHeight - 2));
        IngameGui.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, PANEL_BG);
        IngameGui.fill(panelX, panelY, panelX + panelWidth, panelY + 1, PANEL_BORDER);
        IngameGui.fill(panelX, panelY, panelX + 1, panelY + panelHeight, PANEL_BORDER);

        int row = 0;
        for (int i = player.inventory.armorInventory.size() - 1; i >= 0; --i) {
            ItemStack stack = player.inventory.armorInventory.get(i);
            if (stack == null || stack.isEmpty()) {
                continue;
            }

            int rowY = panelY + row * 20;
            drawItemStack(mc, gui, player, stack, panelX + 3, rowY + 2);

            int maxDamage = stack.getMaxDamage();
            int percent = maxDamage > 0
                    ? Math.max(0, Math.min(100, (maxDamage - stack.getDamage()) * 100 / maxDamage))
                    : 100;
            int color = durabilityColor(percent);
            font.drawStringWithShadow(percent + "%", (float) (panelX + 25),
                    (float) (rowY + 3), color);

            int barX = panelX + 25;
            int barY = rowY + 14;
            int barWidth = 51;
            IngameGui.fill(barX, barY, barX + barWidth, barY + 3, 0xAA263441);
            int fillWidth = Math.max(0, Math.min(barWidth, barWidth * percent / 100));
            if (fillWidth > 0) {
                IngameGui.fill(barX, barY, barX + fillWidth, barY + 3, color);
            }
            ++row;
        }
    }

    /** "Iron Helmet 82%" style label used by the durability HUDs. */
    public static String durability(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "";
        }
        String name = stack.getDisplayName().getString();
        int maxDamage = stack.getMaxDamage();
        if (maxDamage <= 0) {
            return name;
        }
        int remaining = maxDamage - stack.getDamage();
        int percent = Math.max(0, Math.min(100, remaining * 100 / maxDamage));
        return name + " " + percent + "%";
    }

    /** Attack-damage style item name for the held stack, or an empty string. */
    public static String heldItem(PlayerEntity player) {
        if (player == null) {
            return "";
        }
        ItemStack stack = player.getHeldItemMainhand();
        return stack.isEmpty() ? "" : durability(stack);
    }

    /** The player's latency in milliseconds, or -1 when it is unknown. */
    public static int ping(Minecraft mc) {
        if (mc.player == null || mc.getConnection() == null) {
            return -1;
        }
        NetworkPlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUniqueID());
        return info == null ? -1 : info.getResponseTime();
    }

    /** A short, human readable description of what set the player on fire. */
    public static String fireCause(PlayerEntity player) {
        if (player == null || !player.isBurning()) {
            return null;
        }
        if (player.isInLava()) {
            return "WHY FIRE: lava";
        }
        if (player.getLastDamageSource() != null) {
            String type = player.getLastDamageSource().getDamageType();
            if (type != null && !type.isEmpty()) {
                return "WHY FIRE: " + type;
            }
        }
        return "WHY FIRE: fire or lava";
    }

    public static String formatSeconds(int ticks) {
        int seconds = Math.max(0, ticks / 20);
        return seconds + "s";
    }

    /** "1:23" style clock used by potion timers. */
    public static String formatClock(int ticks) {
        int seconds = Math.max(0, ticks / 20);
        int minutes = seconds / 60;
        int remainder = seconds % 60;
        return Integer.toString(minutes) + ":" + (remainder < 10 ? "0" : "") + remainder;
    }

    /** Colour feedback for a percentage, used by durability readouts. */
    public static int durabilityColor(int percent) {
        if (percent >= 60) {
            return TEXT;
        } else if (percent >= 30) {
            return WARN;
        } else {
            return DANGER;
        }
    }

}
