package net.minecraft.client.gui.screen;

import java.util.ArrayList;
import java.util.List;

import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.sp.server.export.WorldConverterEPK;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.world.storage.SaveFormat;
import net.minecraft.world.storage.WorldSummary;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class WorldShareScreen extends Screen {
    private final Screen lastScreen;
    private final List<WorldSummary> worlds = new ArrayList<WorldSummary>();
    private int scroll = 0;

    public WorldShareScreen(Screen lastScreen) {
        super(new StringTextComponent("World Sharing"));
        this.lastScreen = lastScreen;
    }

    protected void init() {
        this.buttons.clear();
        this.children.clear();
        // The constructor runs before Screen.init attaches the Minecraft
        // instance, so the save list has to be read here instead.
        if (this.worlds.isEmpty()) {
            try {
                this.worlds.addAll(this.mc.getSaveLoader().getSaveList());
                this.worlds.sort(null);
            } catch (Exception e) {
                // ignore
            }
        }
        rebuildWorldButtons();
    }

    private void rebuildWorldButtons() {
        this.buttons.clear();
        this.children.clear();
        int w = this.width;
        int h = this.height;
        this.addButton(new Button(w / 2 - 100, h - 30, 200, 20, "Done", b -> this.mc.displayGuiScreen(this.lastScreen)));
        int y = 40;
        int perPage = 6;
        int start = scroll * perPage;
        int end = Math.min(start + perPage, worlds.size());
        for (int i = start; i < end; i++) {
            WorldSummary ws = worlds.get(i);
            String name = ws.getDisplayName();
            Button btn = new Button(this.width - 160, y - 2, 140, 16, "Share (EPK)", b -> {
                try {
                    byte[] data = WorldConverterEPK.exportWorld(ws.getFileName());
                    if (data != null) {
                        EagRuntime.downloadFileWithName(name + ".epk", data);
                    }
                } catch (Exception ignored) {
                }
            });
            this.addButton(btn);
            y += 26;
        }
    }

    public void render(int mouseX, int mouseY, float partialTicks) {
        this.renderBackground();
        this.font.drawStringWithShadow("WORLD SHARING", this.width / 2 - this.font.getStringWidth("WORLD SHARING") / 2, 12, 0xFFFFFFFF);
        int y = 40;
        int perPage = 6;
        int start = scroll * perPage;
        int end = Math.min(start + perPage, worlds.size());
        for (int i = start; i < end; i++) {
            WorldSummary ws = worlds.get(i);
            String name = ws.getDisplayName();
            this.font.drawStringWithShadow(name, 40, y, 0xFFE9F6F3);
            y += 26;
        }
        if (worlds.isEmpty()) {
            this.drawCenteredString(this.font, "No worlds found", this.width / 2, this.height / 2, 0xFF8FA6BA);
        }
        super.render(mouseX, mouseY, partialTicks);
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        int perPage = 6;
        int maxScroll = Math.max(0, (worlds.size() + perPage - 1) / perPage - 1);
        if (amount > 0 && scroll > 0) { scroll--; rebuildWorldButtons(); return true; }
        if (amount < 0 && scroll < maxScroll) { scroll++; rebuildWorldButtons(); return true; }
        return super.mouseScrolled(mouseX, mouseY, amount);
    }

    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256) {
            this.mc.displayGuiScreen(this.lastScreen);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
