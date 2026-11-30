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

    private final long[][] positions;
    private final int[] heads;
    private final int[] sizes;
    private final int levelCount;

    private int size;
    private int minimumLevel;
    private int lastPolledLevel = -1;

    public StarlightLightQueue() {
        this(LEVEL_COUNT, 64);
    }

    /**
     * Creates a queue with the requested initial capacity in each level
     * bucket. Buckets grow independently when they become full.
     */
    public StarlightLightQueue(int initialBucketCapacity) {
        this(LEVEL_COUNT, initialBucketCapacity);
    }

    /**
     * Creates a queue with the requested number of level buckets. Callers
     * that use more than the sixteen light levels (for example chunk-ticket
     * distance graphs) must use this constructor.
     */
    public StarlightLightQueue(int levelCount, int initialBucketCapacity) {
        if (levelCount <= 0) {
            throw new IllegalArgumentException("Level count must be positive");
        }
        if (initialBucketCapacity <= 0) {
            throw new IllegalArgumentException("Initial bucket capacity must be positive");
        }
        this.levelCount = levelCount;
        this.positions = new long[levelCount][];
        this.heads = new int[levelCount];
        this.sizes = new int[levelCount];
        this.minimumLevel = levelCount;
        for (int level = 0; level < levelCount; ++level) {
            this.positions[level] = new long[initialBucketCapacity];
        }
    }

    public void enqueue(int level, long packedPosition) {
        if (level < 0 || level >= this.levelCount) {
            throw new IllegalArgumentException("Level must be between 0 and " + (this.levelCount - 1) + ": " + level);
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

        while (this.minimumLevel < this.levelCount && this.sizes[this.minimumLevel] == 0) {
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
                this.minimumLevel = this.levelCount;
            } else {
                while (this.minimumLevel < this.levelCount && this.sizes[this.minimumLevel] == 0) {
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
        for (int level = 0; level < this.levelCount; ++level) {
            this.heads[level] = 0;
            this.sizes[level] = 0;
        }
        this.size = 0;
        this.minimumLevel = this.levelCount;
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
