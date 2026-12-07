package net.minecraft.client.mod;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Registry of every module compiled into this build.
 *
 * <p>There are two kinds of entries:
 * <ul>
 *     <li><b>Build-time mods</b> discovered under {@code mods/}. Their enabled
 *     state is a list of disabled ids in {@code options.txt}.</li>
 *     <li><b>Built-in features</b> that ship with the client. Their enabled
 *     state is backed by a field in {@link net.minecraft.client.GameSettings},
 *     so users can control every visual, HUD and performance module from one
 *     place.</li>
 * </ul>
 *
 * <p>Fabric JARs cannot be loaded at runtime by this WASM build, so a mod must
 * be part of the build. The generated bootstrap registers every mod found under
 * {@code mods/} and calls its {@link ClientMod} entry point.
 */
public final class ClientModRegistry {

    public static final String CATEGORY_ALL = "All";
    public static final String CATEGORY_HUD = "HUD";
    public static final String CATEGORY_VISUAL = "Visual";
    public static final String CATEGORY_COMBAT = "Combat";
    public static final String CATEGORY_WORLD = "World";
    public static final String CATEGORY_PERFORMANCE = "Performance";
    public static final String CATEGORY_UTILITY = "Utility";

    public static final String[] CATEGORIES = {
            CATEGORY_ALL, CATEGORY_HUD, CATEGORY_VISUAL, CATEGORY_COMBAT,
            CATEGORY_WORLD, CATEGORY_PERFORMANCE, CATEGORY_UTILITY
    };

    private static final Map<String, Entry> MODS = new LinkedHashMap<String, Entry>();
    private static final Set<String> DISABLED = new LinkedHashSet<String>();
    private static String loadingMod;

    private ClientModRegistry() {
    }

    /** Registers a build-time mod. Kept for generated bootstrap compatibility. */
    public static void register(String id, String name, String version, String description, String source) {
        register(id, name, version, description, source, CATEGORY_UTILITY);
    }

    public static void register(String id, String name, String version, String description, String source, String category) {
        if (id == null || id.isEmpty()) {
            throw new IllegalArgumentException("Client mod id must not be empty");
        }
        if (MODS.containsKey(id)) {
            throw new IllegalStateException("Duplicate client mod id: " + id);
        }
        MODS.put(id, new Entry(
                id,
                name == null || name.isEmpty() ? id : name,
                version == null || version.isEmpty() ? "1.0.0" : version,
                description == null ? "" : description,
                source == null || source.isEmpty() ? "built-in" : source,
                normalizeCategory(category),
                null,
                null));
    }

    /**
     * Registers a feature that is built into the client and whose state lives in
     * {@link net.minecraft.client.GameSettings}.
     */
    public static void registerBuiltin(String id, String name, String description, String category,
                                       BooleanSupplier getter, Consumer<Boolean> setter) {
        if (id == null || id.isEmpty()) {
            throw new IllegalArgumentException("Built-in module id must not be empty");
        }
        if (MODS.containsKey(id)) {
            throw new IllegalStateException("Duplicate module id: " + id);
        }
        MODS.put(id, new Entry(
                id,
                name == null || name.isEmpty() ? id : name,
                "1.0.0",
                description == null ? "" : description,
                "built-in",
                normalizeCategory(category),
                getter,
                setter));
    }

    public static Collection<Entry> getMods() {
        return Collections.unmodifiableCollection(new ArrayList<Entry>(MODS.values()));
    }

    public static int getLoadedCount() {
        return MODS.size();
    }

    public static int getEnabledCount() {
        int count = 0;
        for (Entry entry : MODS.values()) {
            if (entry.isEnabled()) {
                ++count;
            }
        }
        return count;
    }

    public static boolean isEnabled(String id) {
        if (id == null) {
            return true;
        }
        Entry entry = MODS.get(id);
        if (entry != null) {
            return entry.isEnabled();
        }
        return !DISABLED.contains(id);
    }

    /** True when the given id belongs to a feature compiled into the client. */
    public static boolean isBuiltin(String id) {
        Entry entry = id == null ? null : MODS.get(id);
        return entry != null && entry.isBuiltin();
    }

    public static Entry getEntry(String id) {
        return id == null ? null : MODS.get(id);
    }

    public static void setEnabled(String id, boolean enabled) {
        if (id == null) {
            return;
        }
        Entry entry = MODS.get(id);
        if (entry != null) {
            entry.setEnabled(enabled);
            return;
        }
        if (enabled) {
            DISABLED.remove(id);
        } else {
            DISABLED.add(id);
        }
    }

    /** Comma separated list of disabled build-time mod ids, stored in options.txt. */
    public static String getDisabledList() {
        StringBuilder builder = new StringBuilder();
        for (String id : DISABLED) {
            Entry entry = MODS.get(id);
            if (entry != null && !entry.isBuiltin()) {
                if (builder.length() > 0) {
                    builder.append(',');
                }
                builder.append(id);
            }
        }
        return builder.toString();
    }

    public static void loadDisabledList(String csv) {
        DISABLED.clear();
        if (csv == null || csv.isEmpty()) {
            return;
        }
        for (String part : csv.split(",")) {
            String id = part.trim();
            if (!id.isEmpty()) {
                DISABLED.add(id);
            }
        }
    }

    public static boolean isEmpty() {
        return MODS.isEmpty();
    }

    public static String getLoadingMod() {
        return loadingMod;
    }

    public static void setLoadingMod(String id) {
        loadingMod = id;
    }

    public static List<String> getCategoriesInUse() {
        Set<String> used = new LinkedHashSet<String>();
        used.add(CATEGORY_ALL);
        for (String category : CATEGORIES) {
            if (CATEGORY_ALL.equals(category)) {
                continue;
            }
            for (Entry entry : MODS.values()) {
                if (category.equals(entry.getCategory())) {
                    used.add(category);
                    break;
                }
            }
        }
        return new ArrayList<String>(used);
    }

    public static List<Entry> search(String query) {
        return search(query, CATEGORY_ALL);
    }

    public static List<Entry> search(String query, String category) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<Entry> result = new ArrayList<Entry>();
        for (Entry entry : MODS.values()) {
            if (category == null || CATEGORY_ALL.equalsIgnoreCase(category)
                    || entry.getCategory().equalsIgnoreCase(category)) {
                if (entry.matches(q)) {
                    result.add(entry);
                }
            }
        }
        return result;
    }

    public static String normalizeCategory(String category) {
        if (category == null || category.trim().isEmpty()) {
            return CATEGORY_UTILITY;
        }
        String value = category.trim();
        for (String known : CATEGORIES) {
            if (known.equalsIgnoreCase(value)) {
                return known;
            }
        }
        return CATEGORY_UTILITY;
    }

    public static final class Entry {
        private final String id;
        private final String name;
        private final String version;
        private final String description;
        private final String source;
        private final String category;
        private final BooleanSupplier enabledGetter;
        private final Consumer<Boolean> enabledSetter;

        Entry(String id, String name, String version, String description, String source, String category,
              BooleanSupplier enabledGetter, Consumer<Boolean> enabledSetter) {
            this.id = id;
            this.name = name;
            this.version = version;
            this.description = description;
            this.source = source;
            this.category = category;
            this.enabledGetter = enabledGetter;
            this.enabledSetter = enabledSetter;
        }

        public String getId() {
            return this.id;
        }

        public String getName() {
            return this.name;
        }

        public String getVersion() {
            return this.version;
        }

        public String getDescription() {
            return this.description;
        }

        public String getSource() {
            return this.source;
        }

        public String getCategory() {
            return this.category;
        }

        public boolean isBuiltin() {
            return this.enabledGetter != null && this.enabledSetter != null;
        }

        public boolean isEnabled() {
            return this.enabledGetter != null ? this.enabledGetter.getAsBoolean() : !DISABLED.contains(this.id);
        }

        public void setEnabled(boolean enabled) {
            if (this.enabledSetter != null) {
                this.enabledSetter.accept(enabled);
            } else if (enabled) {
                DISABLED.remove(this.id);
            } else {
                DISABLED.add(this.id);
            }
        }

        public boolean matches(String query) {
            if (query == null || query.isEmpty()) {
                return true;
            }
            return this.id.toLowerCase(Locale.ROOT).contains(query)
                    || this.name.toLowerCase(Locale.ROOT).contains(query)
                    || this.description.toLowerCase(Locale.ROOT).contains(query)
                    || this.category.toLowerCase(Locale.ROOT).contains(query);
        }
    }

}
