package net.minecraft.item;

/** Compile-time stand-in for Minecraft 1.14's ItemGroup. */
public class ItemGroup {
    public static final ItemGroup BUILDING_BLOCKS = null;
    public static final ItemGroup DECORATIONS = null;
    public static final ItemGroup REDSTONE = null;
    public static final ItemGroup TRANSPORTATION = null;
    public static final ItemGroup MISC = null;
    public static final ItemGroup SEARCH = null;
    public static final ItemGroup FOOD = null;
    public static final ItemGroup TOOLS = null;
    public static final ItemGroup COMBAT = null;
    public static final ItemGroup BREWING = null;
    public static final ItemGroup MATERIALS = null;
    public static final ItemGroup HOTBAR = null;

    protected ItemGroup(int index, String label) {
    }

    public ItemGroup(String label) {
    }

    public int getIndex() {
        return 0;
    }

    public String getTranslationKey() {
        return "";
    }
}
