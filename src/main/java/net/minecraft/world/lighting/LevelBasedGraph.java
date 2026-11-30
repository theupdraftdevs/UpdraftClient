package net.minecraft.world.lighting;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.lighting.starlight.StarlightLightQueue;

/**
 * Level-based propagation graph backed by the Starlight bucket queue.
 *
 * The primitive position map is authoritative: its value stores the target
 * level and queue bucket. Rescheduled and cancelled entries remain in the
 * queue as stale entries and are discarded when polled. This avoids removing
 * positions from separate hash-set buckets.
 */
public abstract class LevelBasedGraph {
    private final int levelCount;
    private final int levelBits;
    private final int levelMask;
    private final StarlightLightQueue updates;
    private final Long2IntOpenHashMap propagationLevels;
    private volatile boolean needsUpdate;

    protected LevelBasedGraph(int levelCount, final int expectedQueueSize, final int expectedPositionCount) {
        if (levelCount <= 0) {
            throw new IllegalArgumentException("Level count must be positive.");
        }

        this.levelCount = levelCount;
        this.levelBits = 32 - Integer.numberOfLeadingZeros(levelCount - 1);
        this.levelMask = (1 << this.levelBits) - 1;
        this.updates = new StarlightLightQueue(levelCount,
                Math.max(1, (expectedQueueSize + levelCount - 1) / levelCount));
        this.propagationLevels = new Long2IntOpenHashMap(expectedPositionCount, 0.5F) {
            protected void rehash(int newSize) {
                if (newSize > expectedPositionCount) {
                    super.rehash(newSize);
                }
            }
        };
        this.propagationLevels.defaultReturnValue(-1);
    }

    private int minLevel(int level1, int level2) {
        return Math.min(Math.min(level1, level2), this.levelCount - 1);
    }

    protected void cancelUpdate(long positionIn) {
        int encoded = this.propagationLevels.get(positionIn);
        if (encoded != -1) {
            int targetLevel = encoded >>> this.levelBits;
            int currentLevel = this.getLevel(positionIn);
            this.removeToUpdate(positionIn, this.minLevel(currentLevel, targetLevel), this.levelCount, true);
            this.refreshPendingState();
        }
    }

    private void removeToUpdate(long position, int level, int maxLevel, boolean removeAll) {
        // Queue entries cannot be removed cheaply. Removing the map entry
        // invalidates every queued copy of this position.
        if (removeAll) {
            this.propagationLevels.remove(position);
        }
    }

    private void addToUpdate(long position, int targetLevel, int queueLevel) {
        int encoded = (targetLevel << this.levelBits) | queueLevel;
        this.propagationLevels.put(position, encoded);
        this.updates.enqueue(queueLevel, position);
    }

    protected void scheduleUpdate(long worldPos) {
        this.scheduleUpdate(worldPos, worldPos, this.levelCount - 1, false);
    }

    protected void scheduleUpdate(long fromPos, long toPos, int newLevel, boolean isDecreasing) {
        int encoded = this.propagationLevels.get(toPos);
        int pendingLevel = encoded == -1 ? -1 : encoded >>> this.levelBits;
        this.propagateLevel(fromPos, toPos, newLevel, this.getLevel(toPos), pendingLevel, isDecreasing);
        this.refreshPendingState();
    }

    private void propagateLevel(long fromPos, long toPos, int newLevel, int previousLevel,
                                int pendingLevel, boolean isDecreasing) {
        if (this.isRoot(toPos)) {
            return;
        }

        newLevel = MathHelper.clamp(newLevel, 0, this.levelCount - 1);
        previousLevel = MathHelper.clamp(previousLevel, 0, this.levelCount - 1);

        boolean hasPendingUpdate;
        if (pendingLevel < 0) {
            hasPendingUpdate = false;
            pendingLevel = previousLevel;
        } else {
            hasPendingUpdate = true;
        }

        int nextLevel;
        if (isDecreasing) {
            nextLevel = Math.min(pendingLevel, newLevel);
        } else {
            nextLevel = MathHelper.clamp(this.computeLevel(toPos, fromPos, newLevel), 0, this.levelCount - 1);
        }

        int oldQueueLevel = this.minLevel(previousLevel, pendingLevel);
        if (previousLevel != nextLevel) {
            int newQueueLevel = this.minLevel(previousLevel, nextLevel);
            if (oldQueueLevel != newQueueLevel && hasPendingUpdate) {
                this.removeToUpdate(toPos, oldQueueLevel, newQueueLevel, false);
            }
            this.addToUpdate(toPos, nextLevel, newQueueLevel);
        } else if (hasPendingUpdate) {
            this.removeToUpdate(toPos, oldQueueLevel, this.levelCount, true);
        }
    }

    protected final void propagateLevel(long fromPos, long toPos, int sourceLevel, boolean isDecreasing) {
        int encoded = this.propagationLevels.get(toPos);
        int pendingLevel = encoded == -1 ? -1 : encoded >>> this.levelBits;
        int edgeLevel = MathHelper.clamp(this.getEdgeLevel(fromPos, toPos, sourceLevel), 0, this.levelCount - 1);

        if (isDecreasing) {
            this.propagateLevel(fromPos, toPos, edgeLevel, this.getLevel(toPos), pendingLevel, true);
        } else {
            int comparisonLevel;
            boolean hadPendingUpdate;
            if (pendingLevel < 0) {
                hadPendingUpdate = false;
                comparisonLevel = MathHelper.clamp(this.getLevel(toPos), 0, this.levelCount - 1);
            } else {
                comparisonLevel = pendingLevel;
                hadPendingUpdate = true;
            }

            if (edgeLevel == comparisonLevel) {
                this.propagateLevel(fromPos, toPos, this.levelCount - 1,
                        hadPendingUpdate ? comparisonLevel : this.getLevel(toPos), pendingLevel, false);
            }
        }
    }

    protected final boolean needsUpdate() {
        return this.needsUpdate;
    }

    protected final int processUpdates(int toUpdateCount) {
        while (toUpdateCount > 0 && !this.updates.isEmpty()) {
            long position = this.updates.poll();
            int queueLevel = this.updates.getLastPolledLevel();
            int encoded = this.propagationLevels.get(position);

            // Every poll consumes budget, including stale entries. Otherwise a
            // large cancelled/rescheduled backlog can monopolize one tick.
            --toUpdateCount;

            // A later schedule/cancel may have superseded this queue entry.
            if (encoded == -1 || (encoded & this.levelMask) != queueLevel) {
                continue;
            }

            int currentLevel = MathHelper.clamp(this.getLevel(position), 0, this.levelCount - 1);
            int targetLevel = encoded >>> this.levelBits;
            this.propagationLevels.remove(position);

            if (targetLevel < currentLevel) {
                this.setLevel(position, targetLevel);
                this.notifyNeighbors(position, targetLevel, true);
            } else if (targetLevel > currentLevel) {
                this.addToUpdate(position, targetLevel, this.minLevel(this.levelCount - 1, targetLevel));
                this.setLevel(position, this.levelCount - 1);
                this.notifyNeighbors(position, currentLevel, false);
            }
        }

        this.refreshPendingState();
        return toUpdateCount;
    }

    private void refreshPendingState() {
        this.needsUpdate = !this.propagationLevels.isEmpty();
        if (!this.needsUpdate) {
            // Drop cancelled/rescheduled duplicates so they cannot accumulate
            // indefinitely while the graph is idle.
            this.updates.clear();
        }
    }

    protected abstract boolean isRoot(long pos);

    protected abstract int computeLevel(long pos, long excludedSourcePos, int level);

    protected abstract void notifyNeighbors(long pos, int level, boolean isDecreasing);

    protected abstract int getLevel(long sectionPosIn);

    protected abstract void setLevel(long sectionPosIn, int level);

    protected abstract int getEdgeLevel(long startPos, long endPos, int startLevel);
}
