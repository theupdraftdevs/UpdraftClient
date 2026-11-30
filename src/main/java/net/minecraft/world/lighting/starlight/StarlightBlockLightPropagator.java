package net.minecraft.world.lighting.starlight;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

/**
 * Isolated Starlight-style block-light propagation kernel.
 *
 * Minecraft-specific chunk, block-state, voxel-shape, and storage rules are
 * supplied by Access. StarlightBlockLightEngine provides the live access.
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
     * Re-propagates the light already present at a position. This is used when
     * an opaque obstruction is removed without changing the position's light.
     *
     * @return number of queue entries processed
     */
    public int propagateFrom(Access access, long position) {
        int light = access.getLight(position);
        if (light <= 1) {
            return 0;
        }

        queue.clear();
        queue.enqueue(15 - light, position);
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
        Set<Long> visited = new HashSet<Long>();
        ArrayList<Long> emitters = new ArrayList<Long>();
        ArrayList<Long> boundaries = new ArrayList<Long>();
        int newEmission = access.getEmission(sourcePosition);
        checkLight(newEmission);

        // Rebuild the previously lit connected component. This deliberately
        // favors correctness over the more complex selective invalidation
        // used by the final optimized engine.
        visited.add(sourcePosition);
        access.setLight(sourcePosition, 0);
        if (newEmission > 0) {
            emitters.add(sourcePosition);
        }
        queue.enqueue(15 - oldLight, sourcePosition);

        int processed = 0;
        while (!queue.isEmpty()) {
            long position = queue.poll();
            ++processed;

            for (int direction = 0; direction < 6; ++direction) {
                long neighbor = access.getNeighbor(position, direction);
                if (!access.canPropagate(position, neighbor, direction)) {
                    // Light outside the cleared component may need to refill it.
                    if (access.getLight(neighbor) > 1) {
                        boundaries.add(neighbor);
                    }
                    continue;
                }
                if (visited.contains(neighbor)) {
                    continue;
                }

                int neighborLight = access.getLight(neighbor);
                int neighborEmission = access.getEmission(neighbor);
                checkLight(neighborEmission);
                if (neighborLight == 0 && neighborEmission == 0) {
                    continue;
                }

                visited.add(neighbor);
                access.setLight(neighbor, 0);
                if (neighborEmission > 0) {
                    emitters.add(neighbor);
                }
                int queueLight = Math.max(neighborLight, neighborEmission);
                queue.enqueue(15 - queueLight, neighbor);
            }
        }

        // Restore every emitter found in the affected component, then let the
        // normal increase pass rebuild the strongest remaining light field.
        for (int i = 0; i < emitters.size(); ++i) {
            long emitter = emitters.get(i);
            int emission = access.getEmission(emitter);
            if (emission > 0) {
                access.setLight(emitter, emission);
                queue.enqueue(15 - emission, emitter);
            }
        }

        // Re-seed unaffected light touching the cleared component. Without
        // this, a second invalidation can strand a brighter neighbour.
        for (int i = 0; i < boundaries.size(); ++i) {
            long boundary = boundaries.get(i);
            int light = access.getLight(boundary);
            if (light > 1) {
                queue.enqueue(15 - light, boundary);
            }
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
