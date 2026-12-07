package net.minecraft.client.gui.screen;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraft.util.registry.Registry;
import net.minecraft.util.text.StringTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class JeiScreen extends Screen {
    private final Screen lastScreen;
    private TextFieldWidget searchField;
    private String query = "";
    private final List<ItemStack> allItems = new ArrayList<ItemStack>();
    private final List<ItemStack> visible = new ArrayList<ItemStack>();
    private int scroll = 0;
    private int cols = 10;
    private int rows = 8;
    private int cell = 18;

    public JeiScreen(Screen lastScreen) {
        super(new StringTextComponent("Item Browser"));
        this.lastScreen = lastScreen;
        java.util.Set<String> seen = new java.util.HashSet<String>();
        for (Item item : Registry.ITEM) {
            if (item == net.minecraft.item.Items.AIR) {
                continue;
            }
            NonNullList<ItemStack> list = NonNullList.create();
            item.fillItemGroup(net.minecraft.item.ItemGroup.SEARCH, list);
            if (list.isEmpty()) {
                list.add(new ItemStack(item));
            }
            for (ItemStack s : list) {
                if (s == null || s.isEmpty() || s.getItem() == net.minecraft.item.Items.AIR) {
                    continue;
                }
                String key = net.minecraft.util.registry.Registry.ITEM.getKey(s.getItem()) + "#" + s.getDamage();
                if (seen.add(key)) {
                    allItems.add(s.copy());
                }
            }
        }
        refresh();
    }

    protected void init() {
        this.buttons.clear();
        this.children.clear();
        int w = this.width;
        int h = this.height;
        this.cols = Math.max(4, (w - 40) / cell);
        this.rows = Math.max(3, (h - 90) / cell);
        this.searchField = new TextFieldWidget(this.font, 20, 24, w - 140, 18, "Search items...");
        this.searchField.setMaxStringLength(64);
        this.searchField.setText(this.query);
        this.searchField.func_212954_a(this::onQuery);
        this.children.add(this.searchField);
        this.searchField.setFocused2(true);
        this.addButton(new Button(w - 110, 24, 90, 18, "Done", b -> this.mc.displayGuiScreen(this.lastScreen)));
        refresh();
    }

    private void onQuery(String t) {
        this.query = t;
        this.scroll = 0;
        refresh();
    }

    private void refresh() {
        visible.clear();
        String q = query.toLowerCase();
        for (ItemStack s : allItems) {
            if (q.isEmpty() || s.getDisplayName().getString().toLowerCase().contains(q)
                    || net.minecraft.util.registry.Registry.ITEM.getKey(s.getItem()).toString().toLowerCase().contains(q)) {
                visible.add(s);
            }
        }
    }

    public void tick() {
        if (searchField != null) searchField.tick();
    }

    public void render(int mouseX, int mouseY, float partialTicks) {
        this.renderBackground();
        this.font.drawStringWithShadow("ITEM BROWSER  (" + visible.size() + ")", 20, 8, 0xFFFFFFFF);
        if (searchField != null) {
            this.fill(20, 24, 20 + searchField.getWidth(), 42, 0x66101A25);
            searchField.render(mouseX, mouseY, partialTicks);
        }
        int startX = 20;
        int startY = 50;
        int perPage = cols * rows;
        int maxScroll = Math.max(0, (visible.size() + perPage - 1) / perPage - 1);
        if (scroll > maxScroll) scroll = maxScroll;
        int start = scroll * perPage;
        int end = Math.min(start + perPage, visible.size());
        int idx = 0;
        for (int i = start; i < end; i++) {
            int col = idx % cols;
            int row = idx / cols;
            int x = startX + col * cell;
            int y = startY + row * cell;
            ItemStack s = visible.get(i);
            RenderHelper.enableGUIStandardItemLighting();
            this.mc.getItemRenderer().renderItemAndEffectIntoGUI(s, x + 1, y + 1);
            RenderHelper.disableStandardItemLighting();
            if (mouseX >= x && mouseX < x + cell && mouseY >= y && mouseY < y + cell) {
                this.renderTooltip(s, mouseX, mouseY);
            }
            idx++;
        }
        // scrollbar hint
        String hint = "Scroll: " + (scroll + 1) + "/" + (maxScroll + 1);
        this.font.drawStringWithShadow(hint, this.width - 100, this.height - 20, 0xFF8FA6BA);
        super.render(mouseX, mouseY, partialTicks);
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int startX = 20;
            int startY = 50;
            int perPage = cols * rows;
            int start = scroll * perPage;
            int end = Math.min(start + perPage, visible.size());
            int idx = 0;
            for (int i = start; i < end; i++) {
                int col = idx % cols;
                int row = idx / cols;
                int x = startX + col * cell;
                int y = startY + row * cell;
                if (mouseX >= x && mouseX < x + cell && mouseY >= y && mouseY < y + cell) {
                    ItemStack s = visible.get(i);
                    if (this.mc.player != null && this.mc.player.abilities.isCreativeMode) {
                        // give item
                        this.mc.player.inventory.addItemStackToInventory(s.copy());
                    }
                    return true;
                }
                idx++;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        int perPage = cols * rows;
        int maxScroll = Math.max(0, (visible.size() + perPage - 1) / perPage - 1);
        if (amount > 0 && scroll > 0) { scroll--; return true; }
        if (amount < 0 && scroll < maxScroll) { scroll++; return true; }
        return super.mouseScrolled(mouseX, mouseY, amount);
    }

    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256) { // ESC
            this.mc.displayGuiScreen(this.lastScreen);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
