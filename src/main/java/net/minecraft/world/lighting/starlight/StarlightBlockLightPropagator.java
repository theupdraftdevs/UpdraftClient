package net.minecraft.world.lighting.starlight;

/**
 * Minimal Starlight-style light-increase propagator.
 *
 * This is an isolated algorithm prototype: it deliberately knows nothing
 * about Minecraft chunks, block states, voxel shapes, or section storage.
 * The caller supplies those rules through Access. It is not wired into the
 * live Minecraft lighting engine yet.
 */
public final class StarlightBlockLightPropagator {
    private final StarlightLightQueue queue = new StarlightLightQueue();

    /**
     * World access required by the propagation kernel.
     *
     * Positions are packed into longs by the caller. Direction indices are
     * stable within this API: 0..5 represent the six axis neighbours.
     */
    public interface Access {
        int getLight(long position);

        void setLight(long position, int light);

        int getOpacity(long position);

        long getNeighbor(long position, int direction);

        boolean canPropagate(long fromPosition, long toPosition, int direction);
    }

    /**
     * Raises light at a source and propagates the increase using a
     * highest-light-first bucket queue. Opacity and face-occlusion rules are
     * supplied by Access so Minecraft-specific geometry stays outside the
     * core algorithm.
     *
     * @return number of queue entries processed
     */
    public int propagateIncrease(Access access, long sourcePosition, int sourceLight) {
        if (sourceLight < 0 || sourceLight > 15) {
            throw new IllegalArgumentException("Light must be between 0 and 15");
        }
        if (sourceLight == 0 || access.getLight(sourcePosition) >= sourceLight) {
            return 0;
        }

        access.setLight(sourcePosition, sourceLight);
        queue.enqueue(15 - sourceLight, sourcePosition);
        int processed = 0;

        while (!queue.isEmpty()) {
            long position = queue.poll();
            int queuedDistance = queue.getLastPolledLevel();
            int light = 15 - queuedDistance;
            ++processed;

            // A brighter route may have superseded this entry.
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

    /** Clears any pending work so this instance can be safely reused. */
    public void clear() {
        this.queue.clear();
    }
}
