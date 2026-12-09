package net.minecraft.client.gui.screen;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.screen.inventory.CreativeScreen;
import net.minecraft.client.gui.theme.ClientTheme;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.mod.ClientModRegistry;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.item.crafting.ShapedRecipe;
import net.minecraft.util.NonNullList;
import net.minecraft.util.registry.Registry;
import net.minecraft.world.World;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * JEI-style item list that docks to the side of any container screen. It shows
 * the search box, paged item grid and, when an item is clicked, the recipes
 * that produce it (left click) or the recipes that use it (right click).
 */
@OnlyIn(Dist.CLIENT)
public class JeiOverlay {
    private static final int COLS = 9;
    private static final int CELL = 18;
    private static final int PANEL_W = COLS * CELL + 12;
    private static final int HEADER_H = 26;
    private static final int FOOTER_H = 18;

    private static List<ItemStack> allItems;
    private static boolean enabled = true;

    private final List<ItemStack> visible = new ArrayList<ItemStack>();
    private final List<IRecipe<?>> recipes = new ArrayList<IRecipe<?>>();

    private Minecraft mc;
    private Screen screen;
    private FontRenderer font;
    private TextFieldWidget search;

    private String query = "";
    private String lastQuery = null;
    private int width;
    private int height;
    private int x;
    private int y;
    private int panelH;
    private int rows;
    private int page;
    private int recipePage;
    private boolean recipeMode;
    private ItemStack selected = ItemStack.EMPTY;

    private World cachedWorld;
    private Map<Item, List<IRecipe<?>>> recipesByOutput;

    public static void toggle() {
        enabled = !enabled;
    }

    public void init(Minecraft mcIn, Screen screenIn, int widthIn, int heightIn,
                     int guiLeft, int guiTop, int guiWidth, int guiHeight) {
        this.mc = mcIn;
        this.screen = screenIn;
        this.font = mcIn.fontRenderer;
        this.width = widthIn;
        this.height = heightIn;
        this.panelH = Math.max(96, Math.min(heightIn - 8, 236));

        int rightX = guiLeft + guiWidth + 4;
        int leftX = guiLeft - PANEL_W - 4;
        if (rightX + PANEL_W <= widthIn - 2) {
            this.x = rightX;
        } else if (leftX >= 2) {
            this.x = leftX;
        } else {
            this.x = Math.max(2, Math.min(widthIn - PANEL_W - 2, rightX));
        }
        this.y = guiTop + guiHeight / 2 - this.panelH / 2;
        this.y = Math.max(4, Math.min(heightIn - 4 - this.panelH, this.y));
        this.rows = Math.max(2, (this.panelH - HEADER_H - FOOTER_H) / CELL);

        if (this.search == null) {
            this.search = new TextFieldWidget(this.font, this.x + 6, this.y + 6,
                    PANEL_W - 12, 14, "Search items...");
            this.search.setMaxStringLength(64);
            this.search.func_212954_a(this::onQuery);
        }
        this.search.x = this.x + 6;
        this.search.y = this.y + 6;
        this.search.setWidth(PANEL_W - 12);
        this.search.setText(this.query);
        this.rebuild();
    }

    private void onQuery(String text) {
        this.query = text == null ? "" : text;
        this.page = 0;
        this.recipeMode = false;
        this.rebuild();
    }

    private void rebuild() {
        this.visible.clear();
        String q = this.query.toLowerCase(Locale.ROOT);
        for (ItemStack stack : allItems()) {
            if (q.isEmpty()
                    || stack.getDisplayName().getString().toLowerCase(Locale.ROOT).contains(q)
                    || Registry.ITEM.getKey(stack.getItem()).toString().toLowerCase(Locale.ROOT).contains(q)) {
                this.visible.add(stack);
            }
        }
        this.page = clampPage(this.page, this.visible.size(), this.perPage());
        this.lastQuery = this.query;
    }

    private static List<ItemStack> allItems() {
        if (allItems != null) {
            return allItems;
        }
        List<ItemStack> list = new ArrayList<ItemStack>();
        java.util.Set<String> seen = new java.util.HashSet<String>();
        for (Item item : Registry.ITEM) {
            if (item == Items.AIR) {
                continue;
            }
            NonNullList<ItemStack> stacks = NonNullList.create();
            item.fillItemGroup(ItemGroup.SEARCH, stacks);
            if (stacks.isEmpty()) {
                stacks.add(new ItemStack(item));
            }
            for (ItemStack stack : stacks) {
                if (stack == null || stack.isEmpty() || stack.getItem() == Items.AIR) {
                    continue;
                }
                String key = Registry.ITEM.getKey(stack.getItem()) + "#" + stack.getDamage();
                if (seen.add(key)) {
                    list.add(stack.copy());
                }
            }
        }
        allItems = Collections.unmodifiableList(list);
        return allItems;
    }

    private int perPage() {
        return COLS * this.rows;
    }

    private static int clampPage(int pageIn, int itemCount, int perPage) {
        int pages = Math.max(1, (itemCount + perPage - 1) / perPage);
        if (pageIn < 0) {
            return 0;
        }
        return pageIn >= pages ? pages - 1 : pageIn;
    }

    private boolean isActive() {
        return enabled && ClientModRegistry.isEnabled("jei")
                && this.mc != null && this.mc.player != null && this.font != null
                && !(this.screen instanceof CreativeScreen);
    }

    private boolean isInside(double mouseX, double mouseY) {
        return mouseX >= this.x && mouseX < this.x + PANEL_W
                && mouseY >= this.y && mouseY < this.y + this.panelH;
    }

    public void tick() {
        if (this.search != null) {
            this.search.tick();
        }
    }

    public void render(int mouseX, int mouseY, float partialTicks) {
        if (!this.isActive() || this.search == null) {
            return;
        }
        if (this.lastQuery == null || !this.lastQuery.equals(this.query)) {
            this.rebuild();
        }

        GlStateManager.disableLighting();
        RenderHelper.disableStandardItemLighting();
        ClientTheme.renderPanel(this.x, this.y, PANEL_W, this.panelH);

        ItemStack hovered = ItemStack.EMPTY;
        if (this.recipeMode) {
            hovered = this.renderRecipes(mouseX, mouseY);
        } else {
            hovered = this.renderItems(mouseX, mouseY);
        }
        if (!hovered.isEmpty()) {
            this.screen.renderTooltip(hovered, mouseX, mouseY);
        }
    }

    private ItemStack renderItems(int mouseX, int mouseY) {
        ItemStack hovered = ItemStack.EMPTY;
        this.search.setVisible(true);
        this.search.render(mouseX, mouseY, 0.0F);

        int perPage = this.perPage();
        int pages = Math.max(1, (this.visible.size() + perPage - 1) / perPage);
        this.page = Math.min(this.page, pages - 1);
        int start = this.page * perPage;
        int end = Math.min(start + perPage, this.visible.size());

        int gridX = this.x + 6;
        int gridY = this.y + HEADER_H;
        for (int i = start; i < end; ++i) {
            int index = i - start;
            int col = index % COLS;
            int row = index / COLS;
            int cellX = gridX + col * CELL;
            int cellY = gridY + row * CELL;
            boolean over = mouseX >= cellX && mouseX < cellX + CELL
                    && mouseY >= cellY && mouseY < cellY + CELL;
            if (over) {
                this.fill(cellX, cellY, cellX + CELL, cellY + CELL, 0x4435EFCB);
                hovered = this.visible.get(i);
            }
            this.drawStack(this.visible.get(i), cellX + 1, cellY + 1);
        }

        this.renderFooter(pages, this.page, mouseX, mouseY);
        return hovered;
    }

    private ItemStack renderRecipes(int mouseX, int mouseY) {
        ItemStack hovered = ItemStack.EMPTY;
        this.search.setVisible(false);
        this.search.setFocused2(false);

        int backX = this.x + 5;
        int backY = this.y + 5;
        boolean overBack = mouseX >= backX && mouseX < backX + 14
                && mouseY >= backY && mouseY < backY + 13;
        this.drawNavBox(backX, backY, "<", overBack, true);
        String title = this.selected.isEmpty()
                ? "Recipes"
                : this.selected.getDisplayName().getFormattedText();
        this.font.drawStringWithShadow(this.font.trimStringToWidth(title, PANEL_W - 32),
                (float) (this.x + 22), (float) (this.y + 7), 0xFFE3F6F2);

        if (this.recipes.isEmpty()) {
            this.font.drawStringWithShadow("No recipes found",
                    (float) (this.x + 10), (float) (this.y + HEADER_H + 8), 0xFF8FA6BA);
            this.renderFooter(1, 0, mouseX, mouseY);
            return hovered;
        }

        this.recipePage = clampPage(this.recipePage, this.recipes.size(), 1);
        IRecipe<?> recipe = this.recipes.get(this.recipePage);
        List<Ingredient> ingredients = recipe.getIngredients();

        int gridW = 3;
        int gridH = 3;
        if (recipe instanceof ShapedRecipe) {
            ShapedRecipe shaped = (ShapedRecipe) recipe;
            gridW = Math.max(1, guaranteedWidth(shaped));
            gridH = Math.max(1, shaped.getHeight());
        } else if (!ingredients.isEmpty()) {
            gridW = Math.min(3, ingredients.size());
            gridH = Math.max(1, (ingredients.size() + gridW - 1) / gridW);
        }

        int gridX = this.x + 8;
        int gridY = this.y + HEADER_H + 8;
        int slots = Math.min(ingredients.size(), gridW * gridH);
        for (int i = 0; i < slots; ++i) {
            int cellX = gridX + (i % gridW) * CELL;
            int cellY = gridY + (i / gridW) * CELL;
            this.drawSlotBackground(cellX, cellY);
            ItemStack stack = firstStack(ingredients.get(i));
            if (!stack.isEmpty()) {
                this.drawStack(stack, cellX + 1, cellY + 1);
                if (mouseX >= cellX && mouseX < cellX + CELL
                        && mouseY >= cellY && mouseY < cellY + CELL) {
                    hovered = stack;
                }
            }
        }

        int arrowX = this.x + PANEL_W - 55;
        int arrowY = gridY + Math.max(0, gridH * CELL / 2 - 5);
        this.font.drawStringWithShadow("->", (float) arrowX, (float) arrowY, ClientTheme.ACCENT);

        int outX = this.x + PANEL_W - 28;
        int outY = gridY + Math.max(0, gridH * CELL / 2 - 9);
        this.drawSlotBackground(outX, outY);
        ItemStack output = recipe.getRecipeOutput();
        if (!output.isEmpty()) {
            this.drawStack(output, outX + 1, outY + 1);
            if (mouseX >= outX && mouseX < outX + CELL && mouseY >= outY && mouseY < outY + CELL) {
                hovered = output;
            }
        }

        String id = recipe.getId() == null ? "" : recipe.getId().getPath();
        this.font.drawStringWithShadow(this.font.trimStringToWidth(id, PANEL_W - 16),
                (float) (this.x + 8), (float) (this.y + this.panelH - FOOTER_H - 11), 0xFF8FA6BA);

        this.renderFooter(this.recipes.size(), this.recipePage, mouseX, mouseY);
        return hovered;
    }

    private static int guaranteedWidth(ShapedRecipe recipe) {
        return recipe.getWidth();
    }

    private void renderFooter(int pages, int currentPage, int mouseX, int mouseY) {
        int footerY = this.y + this.panelH - FOOTER_H + 2;
        boolean overPrev = isIn(mouseX, mouseY, this.x + 6, footerY, 14, 13);
        boolean overNext = isIn(mouseX, mouseY, this.x + PANEL_W - 20, footerY, 14, 13);
        this.drawNavBox(this.x + 6, footerY, "<", overPrev, currentPage > 0);
        this.drawNavBox(this.x + PANEL_W - 20, footerY, ">", overNext, currentPage < pages - 1);
        String label = (currentPage + 1) + " / " + Math.max(1, pages);
        int textWidth = this.font.getStringWidth(label);
        this.font.drawStringWithShadow(label, (float) (this.x + (PANEL_W - textWidth) / 2),
                (float) (footerY + 2), 0xFF8FA6BA);
    }

    private void drawNavBox(int boxX, int boxY, String glyph, boolean hovered, boolean active) {
        int border = active ? (hovered ? ClientTheme.ACCENT : 0xFF22333D) : 0xFF161D23;
        int fill = hovered && active ? 0xFF16232C : 0xFF0E161D;
        this.fill(boxX, boxY, boxX + 14, boxY + 13, fill);
        this.fill(boxX, boxY, boxX + 14, boxY + 1, border);
        this.fill(boxX, boxY + 12, boxX + 14, boxY + 13, border);
        this.fill(boxX, boxY, boxX + 1, boxY + 13, border);
        this.fill(boxX + 13, boxY, boxX + 14, boxY + 13, border);
        int color = active ? (hovered ? ClientTheme.ACCENT : 0xFFE3F6F2) : 0xFF4C5A63;
        this.font.drawStringWithShadow(glyph, (float) (boxX + 4), (float) (boxY + 2), color);
    }

    private void drawSlotBackground(int slotX, int slotY) {
        this.fill(slotX, slotY, slotX + 17, slotY + 17, 0x66101A25);
        this.fill(slotX, slotY, slotX + 17, slotY + 1, 0x6622333D);
        this.fill(slotX, slotY + 16, slotX + 17, slotY + 17, 0x6622333D);
        this.fill(slotX, slotY, slotX + 1, slotY + 17, 0x6622333D);
        this.fill(slotX + 16, slotY, slotX + 17, slotY + 17, 0x6622333D);
    }

    private void drawStack(ItemStack stack, int stackX, int stackY) {
        RenderHelper.enableGUIStandardItemLighting();
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableDepthTest();
        this.mc.getItemRenderer().renderItemAndEffectIntoGUI(stack, stackX, stackY);
        RenderHelper.disableStandardItemLighting();
    }

    private void fill(int left, int top, int right, int bottom, int color) {
        this.screen.fill(left, top, right, bottom, color);
    }

    private static boolean isIn(double mouseX, double mouseY, int left, int top, int w, int h) {
        return mouseX >= left && mouseX < left + w && mouseY >= top && mouseY < top + h;
    }

    private static ItemStack firstStack(Ingredient ingredient) {
        ItemStack[] stacks = ingredient == null ? null : ingredient.getMatchingStacks();
        if (stacks != null) {
            for (ItemStack stack : stacks) {
                if (stack != null && !stack.isEmpty()) {
                    return stack;
                }
            }
        }
        return ItemStack.EMPTY;
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!this.isActive() || this.search == null) {
            return false;
        }
        if (!this.recipeMode && this.search.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (!this.isInside(mouseX, mouseY)) {
            this.search.setFocused2(false);
            return false;
        }

        int footerY = this.y + this.panelH - FOOTER_H + 2;
        if (this.recipeMode) {
            if (isIn(mouseX, mouseY, this.x + 5, this.y + 5, 14, 13)) {
                this.recipeMode = false;
                return true;
            }
            if (isIn(mouseX, mouseY, this.x + 6, footerY, 14, 13)) {
                if (this.recipePage > 0) {
                    --this.recipePage;
                }
                return true;
            }
            if (isIn(mouseX, mouseY, this.x + PANEL_W - 20, footerY, 14, 13)) {
                if (this.recipePage < this.recipes.size() - 1) {
                    ++this.recipePage;
                }
                return true;
            }
            return true;
        }

        int pages = Math.max(1, (this.visible.size() + this.perPage() - 1) / this.perPage());
        if (isIn(mouseX, mouseY, this.x + 6, footerY, 14, 13)) {
            if (this.page > 0) {
                --this.page;
            }
            return true;
        }
        if (isIn(mouseX, mouseY, this.x + PANEL_W - 20, footerY, 14, 13)) {
            if (this.page < pages - 1) {
                ++this.page;
            }
            return true;
        }

        int gridX = this.x + 6;
        int gridY = this.y + HEADER_H;
        int start = this.page * this.perPage();
        for (int i = start; i < this.visible.size() && i < start + this.perPage(); ++i) {
            int index = i - start;
            int cellX = gridX + (index % COLS) * CELL;
            int cellY = gridY + (index / COLS) * CELL;
            if (isIn(mouseX, mouseY, cellX, cellY, CELL, CELL)) {
                this.showRecipes(this.visible.get(i), button == 1);
                return true;
            }
        }
        return true;
    }

    private void showRecipes(ItemStack stack, boolean uses) {
        this.selected = stack.copy();
        this.recipeMode = true;
        this.recipePage = 0;
        this.recipes.clear();
        if (uses) {
            List<IRecipe<?>> all = allRecipes();
            for (IRecipe<?> recipe : all) {
                for (Ingredient ingredient : recipe.getIngredients()) {
                    if (ingredient != null && ingredient.test(this.selected)) {
                        this.recipes.add(recipe);
                        break;
                    }
                }
            }
        } else {
            Item item = stack.getItem();
            List<IRecipe<?>> produced = this.recipesByOutput().get(item);
            if (produced != null) {
                this.recipes.addAll(produced);
            }
        }
    }

    private List<IRecipe<?>> allRecipes() {
        World world = this.mc.world;
        if (world == null) {
            return Collections.emptyList();
        }
        return new ArrayList<IRecipe<?>>(world.getRecipeManager().getRecipes());
    }

    private Map<Item, List<IRecipe<?>>> recipesByOutput() {
        World world = this.mc.world;
        if (world == null) {
            return Collections.emptyMap();
        }
        if (world == this.cachedWorld && this.recipesByOutput != null) {
            return this.recipesByOutput;
        }
        Map<Item, List<IRecipe<?>>> map = new HashMap<Item, List<IRecipe<?>>>();
        for (IRecipe<?> recipe : world.getRecipeManager().getRecipes()) {
            ItemStack output = recipe.getRecipeOutput();
            if (output == null || output.isEmpty()) {
                continue;
            }
            List<IRecipe<?>> list = map.get(output.getItem());
            if (list == null) {
                list = new ArrayList<IRecipe<?>>();
                map.put(output.getItem(), list);
            }
            list.add(recipe);
        }
        this.cachedWorld = world;
        this.recipesByOutput = map;
        return map;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (!this.isActive() || !this.isInside(mouseX, mouseY)) {
            return false;
        }
        int delta = amount > 0.0D ? -1 : (amount < 0.0D ? 1 : 0);
        if (this.recipeMode) {
            int next = this.recipePage + delta;
            if (next >= 0 && next < this.recipes.size()) {
                this.recipePage = next;
            }
        } else {
            int pages = Math.max(1, (this.visible.size() + this.perPage() - 1) / this.perPage());
            int next = this.page + delta;
            if (next >= 0 && next < pages) {
                this.page = next;
            }
        }
        return true;
    }

    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!this.isActive()) {
            return false;
        }
        if (this.search != null && this.search.func_212955_f()) {
            if (keyCode == 256) {
                this.search.setFocused2(false);
                return true;
            }
            if (this.mc.gameSettings.keyBindInventory.matchesKey(keyCode, scanCode)) {
                this.search.setFocused2(false);
                return false;
            }
            if (this.search.keyPressed(keyCode, scanCode, modifiers)) {
                return true;
            }
            if (keyCode != 256) {
                return true;
            }
        }
        if (this.recipeMode) {
            if (keyCode == 256 || keyCode == 259) {
                this.recipeMode = false;
                return true;
            }
            if (keyCode == 262 && this.recipePage < this.recipes.size() - 1) {
                ++this.recipePage;
                return true;
            }
            if (keyCode == 263 && this.recipePage > 0) {
                --this.recipePage;
                return true;
            }
        }
        if (this.mc.gameSettings.keyBindJei.matchesKey(keyCode, scanCode)) {
            toggle();
            return true;
        }
        return false;
    }

    public boolean charTyped(char character, int modifiers) {
        if (!this.isActive() || this.recipeMode || this.search == null) {
            return false;
        }
        return this.search.charTyped(character, modifiers);
    }
}
