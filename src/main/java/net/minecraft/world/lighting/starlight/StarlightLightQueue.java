package net.minecraft.world.lighting.starlight;

import java.util.NoSuchElementException;

/**
 * Primitive priority queue for block-light work, grouped by the sixteen
 * light levels. Packed BlockPos longs are stored without per-entry objects.
 *
 * Duplicate positions are deliberately allowed. Consumers must validate the
 * current light state when processing an entry.
 */
public final class StarlightLightQueue {
    public static final int LEVEL_COUNT = 16;

    private final long[][] positions = new long[LEVEL_COUNT][];
    private final int[] heads = new int[LEVEL_COUNT];
    private final int[] sizes = new int[LEVEL_COUNT];

    private int size;
    private int minimumLevel = LEVEL_COUNT;
    private int lastPolledLevel = -1;

    public StarlightLightQueue() {
        this(64);
    }

    /**
     * Creates a queue with the requested initial capacity in each level
     * bucket. Buckets grow independently when they become full.
     */
    public StarlightLightQueue(int initialBucketCapacity) {
        if (initialBucketCapacity <= 0) {
            throw new IllegalArgumentException("Initial bucket capacity must be positive");
        }
        for (int level = 0; level < LEVEL_COUNT; ++level) {
            this.positions[level] = new long[initialBucketCapacity];
        }
    }

    public void enqueue(int level, long packedPosition) {
        if (level < 0 || level >= LEVEL_COUNT) {
            throw new IllegalArgumentException("Light level must be between 0 and 15: " + level);
        }

        this.ensureCapacity(level);
        int tail = (this.heads[level] + this.sizes[level]) % this.positions[level].length;
        this.positions[level][tail] = packedPosition;
        ++this.sizes[level];
        ++this.size;
        if (level < this.minimumLevel) {
            this.minimumLevel = level;
        }
    }

    /**
     * Removes the next packed position. getLastPolledLevel() returns its
     * bucket level without allocating an entry object.
     */
    public long poll() {
        if (this.size == 0) {
            throw new NoSuchElementException("The Starlight light queue is empty");
        }

        while (this.minimumLevel < LEVEL_COUNT && this.sizes[this.minimumLevel] == 0) {
            ++this.minimumLevel;
        }

        int level = this.minimumLevel;
        int head = this.heads[level];
        long result = this.positions[level][head];
        this.heads[level] = (head + 1) % this.positions[level].length;
        --this.sizes[level];
        --this.size;
        this.lastPolledLevel = level;

        if (this.sizes[level] == 0) {
            this.heads[level] = 0;
            if (this.size == 0) {
                this.minimumLevel = LEVEL_COUNT;
            } else {
                while (this.minimumLevel < LEVEL_COUNT && this.sizes[this.minimumLevel] == 0) {
                    ++this.minimumLevel;
                }
            }
        }

        return result;
    }

    public int getLastPolledLevel() {
        return this.lastPolledLevel;
    }

    public boolean isEmpty() {
        return this.size == 0;
    }

    public int size() {
        return this.size;
    }

    public void clear() {
        for (int level = 0; level < LEVEL_COUNT; ++level) {
            this.heads[level] = 0;
            this.sizes[level] = 0;
        }
        this.size = 0;
        this.minimumLevel = LEVEL_COUNT;
        this.lastPolledLevel = -1;
    }

    private void ensureCapacity(int level) {
        long[] bucket = this.positions[level];
        if (this.sizes[level] == bucket.length) {
            long[] grown = new long[bucket.length << 1];
            for (int i = 0; i < this.sizes[level]; ++i) {
                grown[i] = bucket[(this.heads[level] + i) % bucket.length];
            }
            this.positions[level] = grown;
            this.heads[level] = 0;
        }
    }
}
