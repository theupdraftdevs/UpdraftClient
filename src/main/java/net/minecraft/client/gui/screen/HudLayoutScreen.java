package net.minecraft.client.gui.screen;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import net.minecraft.client.gui.theme.ClientTheme;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.mod.ClientModEvents;
import net.minecraft.client.mod.ClientModRegistry;
import net.minecraft.client.mod.ModHud;
import net.minecraft.client.mod.ModSounds;
import net.minecraft.util.text.StringTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Lets the player move each HUD module to one of six anchors.
 *
 * <p>Every module shares a cursor with the other modules on the same anchor, so
 * choosing a corner moves it out of the way instead of making it overlap an
 * existing readout.
 */
@OnlyIn(Dist.CLIENT)
public class HudLayoutScreen extends Screen {
    private static final int ROWS = 6;
    private static final int COLUMNS = 2;
    private static final int PAGE_SIZE = ROWS * COLUMNS;
    private static final int ROW_HEIGHT = 22;
    private static final int TOP = 48;

    private final Screen lastScreen;
    private final List<String> modIds = new ArrayList<String>();
    private int page;

    public HudLayoutScreen(Screen lastScreen) {
        super(new StringTextComponent("HUD Layout"));
        this.lastScreen = lastScreen;
    }

    protected void init() {
        this.buttons.clear();
        this.children.clear();
        this.modIds.clear();
        this.modIds.addAll(ClientModEvents.getHudModIds());
        Collections.sort(this.modIds, new Comparator<String>() {
            public int compare(String a, String b) {
                return displayName(a).compareToIgnoreCase(displayName(b));
            }
        });

        this.addButton(new Button(this.width / 2 - 100, this.height - 28, 64, 20, "Previous", b -> {
            if (this.page > 0) {
                --this.page;
                this.rebuild();
            }
        }));
        this.addButton(new Button(this.width / 2 - 32, this.height - 28, 64, 20, "Next", b -> {
            if ((this.page + 1) * PAGE_SIZE < this.modIds.size()) {
                ++this.page;
                this.rebuild();
            }
        }));
        this.addButton(new Button(this.width / 2 + 36, this.height - 28, 64, 20, "Reset", b -> {
            for (String id : this.modIds) {
                this.mc.gameSettings.clearHudAnchor(id);
            }
            this.mc.gameSettings.saveOptions();
            ModSounds.confirm(this.mc);
        }));
        this.addButton(new Button(this.width / 2 + 104, this.height - 28, 60, 20, "Done", b -> {
            this.mc.displayGuiScreen(this.lastScreen);
        }));

        int start = this.page * PAGE_SIZE;
        int end = Math.min(start + PAGE_SIZE, this.modIds.size());
        int panelWidth = this.panelWidth();
        int left = this.panelLeft();
        int colWidth = (panelWidth - 24) / COLUMNS;
        for (int i = start; i < end; ++i) {
            String id = this.modIds.get(i);
            int slot = i - start;
            int col = slot / ROWS;
            int row = slot % ROWS;
            int x = left + 12 + col * colWidth;
            int y = TOP + row * ROW_HEIGHT;
            this.addButton(new Button(x + colWidth - 54, y, 16, 16, "<", b -> this.cycle(id, -1)));
            this.addButton(new Button(x + colWidth - 34, y, 16, 16, ">", b -> this.cycle(id, 1)));
        }
    }

    private void rebuild() {
        int page = this.page;
        this.init();
        this.page = page;
    }

    private void cycle(String id, int direction) {
        int current = this.mc.gameSettings.getHudAnchor(id);
        int next;
        if (current < 0) {
            next = direction > 0 ? ModHud.ANCHOR_RIGHT : ModHud.ANCHOR_BOTTOM_RIGHT;
        } else {
            next = (current + direction + ModHud.ANCHOR_NAMES.length) % ModHud.ANCHOR_NAMES.length;
        }
        this.mc.gameSettings.setHudAnchor(id, next);
        this.mc.gameSettings.saveOptions();
        ModSounds.toggle(this.mc, true);
    }

    public void render(int mouseX, int mouseY, float partialTicks) {
        this.renderBackground();
        int panelWidth = this.panelWidth();
        int left = this.panelLeft();
        int bottom = this.height - 36;
        ClientTheme.renderPanel(left, 18, panelWidth, bottom - 18);

        this.font.drawStringWithShadow("HUD LAYOUT", left + 14, 27, 0xFFFFFFFF);
        String hint = "MOVE EACH READOUT - SAME-ANCHOR MODULES STACK";
        this.font.drawStringWithShadow(hint, left + 14, 39, 0xFF8FA6BA);

        int start = this.page * PAGE_SIZE;
        int end = Math.min(start + PAGE_SIZE, this.modIds.size());
        int colWidth = (panelWidth - 24) / COLUMNS;
        for (int i = start; i < end; ++i) {
            String id = this.modIds.get(i);
            int slot = i - start;
            int col = slot / ROWS;
            int row = slot % ROWS;
            int x = left + 12 + col * colWidth;
            int y = TOP + row * ROW_HEIGHT;
            this.fill(x, y - 2, x + colWidth - 4, y + 17, 0x66101A25);
            this.fill(x, y - 2, x + 2, y + 17, ClientTheme.ACCENT);

            String name = this.font.trimStringToWidth(displayName(id), colWidth - 78);
            this.font.drawStringWithShadow(name, x + 7, y + 4, 0xFFE9F6F3);
            int anchor = this.mc.gameSettings.getHudAnchor(id);
            String label = this.font.trimStringToWidth(ModHud.getAnchorLabel(anchor), 42);
            this.font.drawStringWithShadow(label, x + colWidth - 62 - this.font.getStringWidth(label), y + 4,
                    anchor < 0 ? 0xFF8FA6BA : ClientTheme.ACCENT);
        }

        if (this.modIds.isEmpty()) {
            this.drawCenteredString(this.font, "No HUD modules are registered yet", this.width / 2, this.height / 2,
                    0xFF8FA6BA);
        } else if (this.modIds.size() > PAGE_SIZE) {
            String pages = "PAGE " + (this.page + 1) + " / " + ((this.modIds.size() + PAGE_SIZE - 1) / PAGE_SIZE);
            this.font.drawStringWithShadow(pages, left + panelWidth - 14 - this.font.getStringWidth(pages),
                    this.height - 23, 0xFF8FA6BA);
        }

        super.render(mouseX, mouseY, partialTicks);
    }

    private static String displayName(String id) {
        ClientModRegistry.Entry entry = ClientModRegistry.getEntry(id);
        return entry == null ? id : entry.getName();
    }

    private int panelWidth() {
        return Math.min(520, this.width - 20);
    }

    private int panelLeft() {
        return (this.width - this.panelWidth()) / 2;
    }
}
