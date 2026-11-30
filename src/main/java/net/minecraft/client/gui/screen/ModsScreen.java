package net.minecraft.client.gui.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import net.minecraft.client.GameSettings;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.text.StringTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Updraft's client mod browser.
 *
 * Implemented entries are live settings. Planned entries are deliberately
 * disabled so the menu never presents an unfinished feature as functional.
 */
@OnlyIn(Dist.CLIENT)
public class ModsScreen extends Screen {
    private static final String ALL = "All";
    private static final String VISUAL = "Visual";
    private static final String HUD = "HUD";
    private static final String MOVEMENT = "Movement";
    private static final String WORLD = "World";
    private static final String PERFORMANCE = "Performance";
    private static final String UTILITY = "Utility";
    private static final String[] CATEGORIES = {
            ALL, VISUAL, HUD, MOVEMENT, WORLD, PERFORMANCE, UTILITY
    };
    private static final int MODULES_PER_PAGE = 6;

    private final Screen lastScreen;
    private final GameSettings settings;
    private String selectedCategory = ALL;
    private int page;
    private int visiblePageCount = 1;
    private final List<Module> visibleModules = new ArrayList<Module>();

    public ModsScreen(Screen lastScreen, GameSettings settings) {
        super(new StringTextComponent("Updraft Client"));
        this.lastScreen = lastScreen;
        this.settings = settings;
    }

    protected void init() {
        this.buttons.clear();
        this.children.clear();
        this.visibleModules.clear();

        int sidebarX = Math.max(12, this.width / 2 - 330);
        int mainX = sidebarX + 128;
        int mainWidth = Math.min(520, this.width - mainX - 18);

        for (int i = 0; i < CATEGORIES.length; ++i) {
            final String category = CATEGORIES[i];
            Button tab = this.addButton(new Button(sidebarX, 76 + i * 29, 112, 23,
                    (category.equals(this.selectedCategory) ? "> " : "") + category,
                    button -> {
                        this.selectedCategory = category;
                        this.page = 0;
                        this.init();
                    }));
            tab.active = !category.equals(this.selectedCategory);
        }

        List<Module> modules = this.createModules();
        List<Module> filtered = new ArrayList<Module>();
        for (Module module : modules) {
            if (ALL.equals(this.selectedCategory) || this.selectedCategory.equals(module.category)) {
                filtered.add(module);
            }
        }

        int pageCount = Math.max(1, (filtered.size() + MODULES_PER_PAGE - 1) / MODULES_PER_PAGE);
        this.visiblePageCount = pageCount;
        this.page = Math.max(0, Math.min(this.page, pageCount - 1));
        int start = this.page * MODULES_PER_PAGE;
        int end = Math.min(start + MODULES_PER_PAGE, filtered.size());

        int cardWidth = Math.max(150, (mainWidth - 16) / 2 - 5);
        for (int i = start; i < end; ++i) {
            final Module module = filtered.get(i);
            this.visibleModules.add(module);
            int local = i - start;
            int x = mainX + 8 + (local % 2) * (cardWidth + 8);
            int y = 94 + (local / 2) * 76;
            String state = module.available
                    ? (module.enabled.getAsBoolean() ? "  ON" : "  OFF")
                    : "  SOON";
            Button toggle = this.addButton(new Button(x, y, cardWidth, 27,
                    module.name + state, button -> {
                        if (module.available) {
                            module.setter.accept(!module.enabled.getAsBoolean());
                            this.settings.saveOptions();
                            this.init();
                        }
                    }));
            toggle.active = module.available;
        }

        this.addButton(new Button(mainX + 8, this.height - 34, 72, 20, "Previous", button -> {
            if (this.page > 0) {
                --this.page;
                this.init();
            }
        })).active = this.page > 0;

        this.addButton(new Button(mainX + 164, this.height - 34, 72, 20, "Next", button -> {
            if (this.page + 1 < pageCount) {
                ++this.page;
                this.init();
            }
        })).active = this.page + 1 < pageCount;

        this.addButton(new Button(this.width - 104, this.height - 34, 92, 20, "Done", button -> {
            this.mc.displayGuiScreen(this.lastScreen);
        }));
    }

    private List<Module> createModules() {
        List<Module> modules = new ArrayList<Module>();

        modules.add(Module.live("Fullbright", "Brighter world lighting", VISUAL,
                () -> this.settings.modFullbright, value -> this.settings.modFullbright = value));
        modules.add(Module.live("No Damage Tint", "Removes the red hurt flash", VISUAL,
                () -> this.settings.modNoDamageTint, value -> this.settings.modNoDamageTint = value));
        modules.add(Module.live("No Death Animation", "Keeps the normal model pose on death", VISUAL,
                () -> this.settings.modNoDeathAnimation, value -> this.settings.modNoDeathAnimation = value));
        modules.add(Module.live("Custom Crosshair", "Simple high-contrast crosshair", VISUAL,
                () -> this.settings.modCustomCrosshair, value -> this.settings.modCustomCrosshair = value));
        modules.add(Module.live("Low Fire", "Moves the first-person fire overlay down", VISUAL,
                () -> this.settings.modLowFire, value -> this.settings.modLowFire = value));
        modules.add(Module.live("Low Shield", "Reduces the first-person shield obstruction", VISUAL,
                () -> this.settings.modLowShield, value -> this.settings.modLowShield = value));
        modules.add(Module.planned("Shaders", "Shader support and presets need a client-specific pass", VISUAL));
        modules.add(Module.planned("No Tint", "Removes remaining screen and entity tint effects", VISUAL));

        modules.add(Module.live("Armor HUD", "Shows equipped armor durability", HUD,
                () -> this.settings.modArmorHud, value -> this.settings.modArmorHud = value));
        modules.add(Module.live("Totem Counter", "Counts totems in inventory and offhand", HUD,
                () -> this.settings.modTotemCounter, value -> this.settings.modTotemCounter = value));
        modules.add(Module.live("Shield Status", "Shows shield state in the HUD", HUD,
                () -> this.settings.modShieldStatus, value -> this.settings.modShieldStatus = value));

        modules.add(Module.live("Freelook", "Look around without rotating your player", MOVEMENT,
                () -> this.settings.modFreelook, value -> this.settings.modFreelook = value));
        modules.add(Module.live("Zoom", "Smooth hold-to-zoom on the C key", MOVEMENT,
                () -> this.settings.modZoom, value -> this.settings.modZoom = value));

        modules.add(Module.live("Waypoints", "Saves and displays position waypoints", WORLD,
                () -> this.settings.modWaypoints, value -> this.settings.modWaypoints = value));
        modules.add(Module.live("Combat Hitboxes", "Renders combat entity hitboxes", WORLD,
                () -> this.settings.modCombatHitboxes, value -> this.settings.modCombatHitboxes = value));
        modules.add(Module.live("Block Waypoints", "Press B while looking at a block to save its exact position", WORLD,
                () -> this.settings.modWaypoints, value -> this.settings.modWaypoints = value));
        modules.add(Module.planned("Litematica Schematics", "Schematic placement and rendering", WORLD));
        modules.add(Module.planned("Via Entities", "Entity compatibility support", WORLD));
        modules.add(Module.planned("Trident", "Trident-focused client improvements", WORLD));

        modules.add(Module.planned("Sodium", "Partial source is present; renderer integration is unfinished", PERFORMANCE));
        modules.add(Module.planned("Embeddium", "Alternative renderer compatibility layer", PERFORMANCE));
        modules.add(Module.planned("FerriteCore", "Memory usage reductions", PERFORMANCE));
        modules.add(Module.planned("Lithium", "Gameplay and server-tick optimizations", PERFORMANCE));
        modules.add(Module.planned("Concurrent Chunk Management", "Parallel chunk work and scheduling", PERFORMANCE));
        modules.add(Module.planned("Clumps", "Combines nearby experience orbs", PERFORMANCE));
        modules.add(Module.planned("Krypton", "Network stack optimizations", PERFORMANCE));
        modules.add(Module.planned("Bad Optimization", "Optimization feature needs its exact scope defined", PERFORMANCE));

        modules.add(Module.planned("Lunar Mods", "Lunar-style client feature collection", UTILITY));
        modules.add(Module.planned("Bactero Mod", "Not integrated yet", UTILITY));
        modules.add(Module.planned("Simple Voice Chat", "Requires a compatible voice server protocol", UTILITY));
        return modules;
    }

    public void removed() {
        this.settings.saveOptions();
    }

    public void render(int mouseX, int mouseY, float partialTicks) {
        this.renderBackground();
        int sidebarX = Math.max(12, this.width / 2 - 330);
        int mainX = sidebarX + 128;
        int mainWidth = Math.min(520, this.width - mainX - 18);

        this.fill(sidebarX - 8, 14, this.width - 10, this.height - 12, 0xE9101722);
        this.fill(sidebarX - 8, 14, this.width - 10, 58, 0xFF172536);
        this.fill(sidebarX - 8, 65, sidebarX + 118, this.height - 42, 0xB814202D);
        this.fill(mainX, 65, mainX + mainWidth, this.height - 42, 0xA814202D);

        this.font.drawStringWithShadow("UPDRAFT CLIENT", sidebarX, 24, 0xFFFFFFFF);
        this.font.drawStringWithShadow("MODS  /  SETTINGS", sidebarX, 40, 0xFF8EA5BA);
        this.font.drawStringWithShadow(this.selectedCategory.toUpperCase(), mainX + 8, 72, 0xFF70D6C4);
        this.font.drawStringWithShadow("Toggle a module to enable or disable it", mainX + 8, 82, 0xFF8EA5BA);
        this.font.drawStringWithShadow("PAGE " + (this.page + 1) + " / " + this.visiblePageCount, mainX + 92, this.height - 28, 0xFF8EA5BA);

        for (int i = 0; i < this.visibleModules.size(); ++i) {
            Module module = this.visibleModules.get(i);
            int local = i;
            int x = mainX + 8 + (local % 2) * (Math.max(150, (mainWidth - 16) / 2 - 5) + 8);
            int y = 94 + (local / 2) * 76;
            this.fill(x, y + 29, x + Math.max(150, (mainWidth - 16) / 2 - 5), y + 62, 0x66101A25);
            this.font.drawStringWithShadow(module.description, x + 5, y + 37, 0xFF9AAFC0);
            this.font.drawStringWithShadow(module.available ? "READY" : "IN DEVELOPMENT",
                    x + 5, y + 50, module.available ? 0xFF62D6A7 : 0xFFE0B36B);
        }

        super.render(mouseX, mouseY, partialTicks);
    }

    private static final class Module {
        final String name;
        final String description;
        final String category;
        final boolean available;
        final BooleanSupplier enabled;
        final Consumer<Boolean> setter;

        private Module(String name, String description, String category, boolean available,
                       BooleanSupplier enabled, Consumer<Boolean> setter) {
            this.name = name;
            this.description = description;
            this.category = category;
            this.available = available;
            this.enabled = enabled;
            this.setter = setter;
        }

        static Module live(String name, String description, String category,
                           BooleanSupplier enabled, Consumer<Boolean> setter) {
            return new Module(name, description, category, true, enabled, setter);
        }

        static Module planned(String name, String description, String category) {
            return new Module(name, description, category, false, () -> false, value -> { });
        }
    }
}
