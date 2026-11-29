package net.minecraft.world.lighting.starlight;

import net.minecraft.world.chunk.NibbleArray;

/**
 * Mutable light data for one 16x16x16 section. The existing NibbleArray
 * representation is retained for chunk and packet compatibility.
 */
public final class StarlightSection {
    private final NibbleArray data;
    private boolean dirty;

    public StarlightSection() {
        this(new NibbleArray(), false);
    }

    public StarlightSection(NibbleArray data) {
        this(data, false);
    }

    private StarlightSection(NibbleArray data, boolean dirty) {
        if (data == null) {
            throw new IllegalArgumentException("Section light data cannot be null");
        }
        this.data = data;
        this.dirty = dirty;
    }

    public int getLight(int x, int y, int z) {
        return this.data.get(x & 15, y & 15, z & 15);
    }

    /** Sets a local light value; returns true only when the value changed. */
    public boolean setLight(int x, int y, int z, int level) {
        int clampedLevel = level < 0 ? 0 : Math.min(level, 15);
        int localX = x & 15;
        int localY = y & 15;
        int localZ = z & 15;
        if (this.data.get(localX, localY, localZ) == clampedLevel) {
            return false;
        }
        this.data.set(localX, localY, localZ, clampedLevel);
        this.dirty = true;
        return true;
    }

    public NibbleArray getData() {
        return this.data;
    }

    public boolean isDirty() {
        return this.dirty;
    }

    public void clearDirty() {
        this.dirty = false;
    }

    /** Creates an independent snapshot and preserves the dirty state. */
    public StarlightSection copy() {
        return new StarlightSection(this.data.copy(), this.dirty);
    }
}
