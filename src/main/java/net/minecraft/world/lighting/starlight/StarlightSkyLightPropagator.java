package net.minecraft.world.lighting.starlight;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Isolated Starlight-style sky-light propagation kernel.
 *
 * Sky light differs from block light in two ways. Positions that are open to
 * the sky are sources of level 15, and a level-15 value travelling straight
 * down through a fully transparent block does not attenuate. Every other
 * edge attenuates by at least one level. Minecraft-specific chunk, block,
 * shape, and storage rules are supplied by {@link Access}.
 *
 * Direction indices follow {@code Direction.values()}: 0 down, 1 up,
 * 2 north, 3 south, 4 west, 5 east.
 */
public final class StarlightSkyLightPropagator {
    public static final int DIRECTION_DOWN = 0;
    public static final int DIRECTION_UP = 1;
    public static final int DIRECTION_NORTH = 2;
    public static final int DIRECTION_SOUTH = 3;
    public static final int DIRECTION_WEST = 4;
    public static final int DIRECTION_EAST = 5;

    private final StarlightLightQueue queue = new StarlightLightQueue();

    public interface Access {
        int getLight(long position);

        void setLight(long position, int light);

        int getOpacity(long position);

        long getNeighbor(long position, int direction);

        boolean canPropagate(long fromPosition, long toPosition, int direction);

        /** True when sky light reaches this position without attenuation. */
        boolean isSkyExposed(long position);
    }

    /**
     * Raises sky light from a position. The bucket queue processes brighter
     * light first; stale entries are ignored when a brighter route supersedes
     * them.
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
     * Re-propagates the light already present at a position. This is used for
     * sky light that becomes visible again, or when a boundary position gains
     * an additional path.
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
     * Removes or lowers sky light and repairs the affected field.
     *
     * The first pass walks positions whose stored light is exactly what the
     * removed position used to supply. Positions that do not match are kept:
     * they either received less light through another route or hold their own
     * source, and they are re-seeded so the rebuild can use them. Cleared
     * positions that are still open to the sky are restored directly.
     *
     * @param oldLight the light level held by the changed position before the
     *                 caller changed its block state
     * @return total invalidation and refill queue entries processed
     */
    public int propagateDecrease(Access access, long sourcePosition, int oldLight) {
        if (oldLight < 1 || oldLight > 15) {
            throw new IllegalArgumentException("Old light must be between 1 and 15");
        }

        queue.clear();
        Set<Long> visited = new HashSet<Long>();
        List<Long> cleared = new ArrayList<Long>();
        List<Long> boundaries = new ArrayList<Long>();

        visited.add(sourcePosition);
        access.setLight(sourcePosition, 0);
        queue.enqueue(15 - oldLight, sourcePosition);

        int processed = 0;
        while (!queue.isEmpty()) {
            long position = queue.poll();
            int light = 15 - queue.getLastPolledLevel();
            ++processed;

            for (int direction = 0; direction < 6; ++direction) {
                long neighbor = access.getNeighbor(position, direction);
                int neighborLight = access.getLight(neighbor);
                if (neighborLight <= 0) {
                    continue;
                }

                int expected = propagate(light, direction, access.getOpacity(neighbor));
                if (neighborLight != expected) {
                    // This position receives its light from somewhere else.
                    // Keep it and let the rebuild use it as a boundary seed.
                    if (neighborLight > 1) {
                        boundaries.add(neighbor);
                    }
                    continue;
                }

                if (!visited.add(neighbor)) {
                    continue;
                }

                access.setLight(neighbor, 0);
                cleared.add(neighbor);
                queue.enqueue(15 - neighborLight, neighbor);
            }
        }

        // Restore the parts of the cleared component that are still exposed
        // to the sky. This is what makes direct sunlight come back after a
        // roof is removed.
        for (int i = 0; i < cleared.size(); ++i) {
            long position = cleared.get(i);
            if (access.isSkyExposed(position)) {
                access.setLight(position, 15);
                queue.enqueue(0, position);
            }
        }

        // Re-seed unaffected light touching the cleared component.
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

                int candidate = propagate(light, direction, opacity);
                if (candidate > access.getLight(neighbor)) {
                    access.setLight(neighbor, candidate);
                    queue.enqueue(15 - candidate, neighbor);
                }
            }
        }
        return processed;
    }

    /**
     * Computes the light a neighbour receives. Sky light at full strength
     * travels straight down through fully transparent blocks without loss;
     * every other edge loses at least one level.
     */
    static int propagate(int light, int direction, int opacity) {
        if (opacity >= 15) {
            return 0;
        }
        if (direction == DIRECTION_DOWN && light == 15 && opacity == 0) {
            return 15;
        }
        return light - Math.max(1, opacity);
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
