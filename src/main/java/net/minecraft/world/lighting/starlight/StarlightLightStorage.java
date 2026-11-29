package net.minecraft.world.lighting.starlight;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.world.chunk.NibbleArray;

/**
 * Primitive-keyed working storage for Starlight section data.
 *
 * This is an isolated working set. LightDataMap remains authoritative for
 * published light data, copy-on-write snapshots, and packet serialization.
 */
public final class StarlightLightStorage {
    private final Long2ObjectOpenHashMap<StarlightSection> sections =
            new Long2ObjectOpenHashMap<StarlightSection>();

    public StarlightSection getSection(long sectionPosition) {
        return this.sections.get(sectionPosition);
    }

    public StarlightSection getOrCreateSection(long sectionPosition) {
        StarlightSection section = this.sections.get(sectionPosition);
        if (section == null) {
            section = new StarlightSection();
            this.sections.put(sectionPosition, section);
        }
        return section;
    }

    public void setSection(long sectionPosition, NibbleArray data) {
        if (data == null) {
            this.sections.remove(sectionPosition);
        } else {
            this.sections.put(sectionPosition, new StarlightSection(data));
        }
    }

    public StarlightSection removeSection(long sectionPosition) {
        return this.sections.remove(sectionPosition);
    }

    public boolean hasSection(long sectionPosition) {
        return this.sections.containsKey(sectionPosition);
    }

    public int size() {
        return this.sections.size();
    }

    public boolean isEmpty() {
        return this.sections.isEmpty();
    }

    public void clear() {
        this.sections.clear();
    }
}
