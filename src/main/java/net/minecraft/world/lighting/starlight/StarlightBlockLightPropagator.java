package net.minecraft.world.lighting.starlight;

/**
 * Isolated Starlight-style block-light propagation kernel.
 *
 * Minecraft-specific chunk, block-state, voxel-shape, and storage rules are
 * supplied by Access. This prototype is not wired into the live game engine.
 */
public final class StarlightBlockLightPropagator {
    private final StarlightLightQueue queue = new StarlightLightQueue();

    public interface Access {
        int getLight(long position);

        void setLight(long position, int light);

        int getOpacity(long position);

        int getEmission(long position);

        long getNeighbor(long position, int direction);

        boolean canPropagate(long fromPosition, long toPosition, int direction);
    }

    /**
     * Raises light from a source. The bucket queue processes brighter light
     * first; stale entries are ignored when a brighter route supersedes them.
     *
     * @return number of queue entries processed
     */
    public int propagateIncrease(Access access, long sourcePosition, int sourceLight) {
        checkLight(sourceLight);
        if (sourceLight == 0 || access.getLight(sourcePosition) >= sourceLight) {
            return 0;
        }

        access.setLight(sourcePosition, sourceLight);
        queue.enqueue(15 - sourceLight, sourcePosition);
        return drainIncreaseQueue(access);
    }

    /**
     * Removes or lowers a light source and repairs the affected light field.
     *
     * The first pass invalidates lower-level light that may have depended on
     * the changed source. Unaffected boundary light sources are then queued
     * for an increase pass, which restores illumination from alternate paths.
     * Duplicate boundary seeds are harmless and are discarded when stale.
     *
     * @param oldLight the light level held by the changed position before the
     *                 caller changed its block/emission state
     * @return total invalidation and refill queue entries processed
     */
    public int propagateDecrease(Access access, long sourcePosition, int oldLight) {
        if (oldLight < 1 || oldLight > 15) {
            throw new IllegalArgumentException("Old light must be between 1 and 15");
        }

        queue.clear();
        long[] refillSeeds = new long[16];
        int refillSize = 0;

        int newEmission = access.getEmission(sourcePosition);
        checkLight(newEmission);
        access.setLight(sourcePosition, newEmission);
        queue.enqueue(15 - oldLight, sourcePosition);

        int processed = 0;
        while (!queue.isEmpty()) {
            long position = queue.poll();
            int previousLight = 15 - queue.getLastPolledLevel();
            ++processed;

            // Another path may already have restored this position.
            if (access.getLight(position) >= previousLight) {
                continue;
            }

            for (int direction = 0; direction < 6; ++direction) {
                long neighbor = access.getNeighbor(position, direction);
                if (!access.canPropagate(position, neighbor, direction)) {
                    continue;
                }

                int neighborLight = access.getLight(neighbor);
                if (neighborLight == 0) {
                    continue;
                }

                int neighborEmission = access.getEmission(neighbor);
                checkLight(neighborEmission);
                if (neighborLight < previousLight) {
                    if (neighborEmission == 0) {
                        access.setLight(neighbor, 0);
                        queue.enqueue(15 - neighborLight, neighbor);
                        continue;
                    }
                    // Keep the emitter, but discard any extra light that came
                    // from the source currently being invalidated.
                    access.setLight(neighbor, neighborEmission);
                }
                if (refillSize == refillSeeds.length) {
                    long[] grown = new long[refillSeeds.length << 1];
                    System.arraycopy(refillSeeds, 0, grown, 0, refillSize);
                    refillSeeds = grown;
                }
                refillSeeds[refillSize++] = neighbor;
            }
        }

        // Invalidation can clear the changed position when a neighbouring
        // dependent node is processed. Restore its own emission explicitly;
        // level-one light is not expanded by the increase queue.
        if (newEmission > access.getLight(sourcePosition)) {
            access.setLight(sourcePosition, newEmission);
        }

        // Refill from every surviving boundary source, plus the changed
        // position itself if it still emits light.
        for (int i = 0; i < refillSize; ++i) {
            long seed = refillSeeds[i];
            int light = access.getLight(seed);
            if (light > 0) {
                queue.enqueue(15 - light, seed);
            }
        }
        if (newEmission > 0) {
            queue.enqueue(15 - newEmission, sourcePosition);
        }

        processed += drainIncreaseQueue(access);
        return processed;
    }

    private int drainIncreaseQueue(Access access) {
        int processed = 0;
        while (!queue.isEmpty()) {
            long position = queue.poll();
            int light = 15 - queue.getLastPolledLevel();
            ++processed;

            if (access.getLight(position) != light || light <= 1) {
                continue;
            }

            for (int direction = 0; direction < 6; ++direction) {
                long neighbor = access.getNeighbor(position, direction);
                if (!access.canPropagate(position, neighbor, direction)) {
                    continue;
                }

                int opacity = access.getOpacity(neighbor);
                if (opacity >= 15) {
                    continue;
                }

                int candidate = light - Math.max(1, opacity);
                if (candidate > access.getLight(neighbor)) {
                    access.setLight(neighbor, candidate);
                    queue.enqueue(15 - candidate, neighbor);
                }
            }
        }
        return processed;
    }

    private static void checkLight(int light) {
        if (light < 0 || light > 15) {
            throw new IllegalArgumentException("Light must be between 0 and 15");
        }
    }

    /** Clears pending work so this instance can be reused. */
    public void clear() {
        this.queue.clear();
    }
}
