package net.minecraft.world.lighting.starlight;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** Dependency-free tests for the isolated sky-light propagation kernel. */
public final class StarlightSkyLightPropagatorTest {
    private static final int COORDINATE_OFFSET = 1 << 20;
    private static final int WORLD_TOP = 8;

    private StarlightSkyLightPropagatorTest() {
    }

    public static void main(String[] args) {
        testOpenColumn();
        testRoofBlocksSky();
        testRoofedColumnIsRestoredWhenOpened();
        testPartialOpacity();
        testRandomizedDecreaseAgainstReference();
        System.out.println("StarlightSkyLightPropagator: all tests passed");
    }

    private static void testOpenColumn() {
        Grid grid = new Grid();
        StarlightSkyLightPropagator propagator = new StarlightSkyLightPropagator();
        propagator.propagateIncrease(grid, grid.pos(4, WORLD_TOP, 4), 15);

        for (int y = 0; y <= WORLD_TOP; ++y) {
            assertEquals(15, grid.getLight(grid.pos(4, y, 4)), "open column at y=" + y);
        }
        assertEquals(14, grid.getLight(grid.pos(5, WORLD_TOP, 4)), "side falloff");
        assertEquals(14, grid.getLight(grid.pos(4, WORLD_TOP - 1, 5)), "side falloff below");
    }

    private static void testRoofBlocksSky() {
        Grid grid = new Grid();
        grid.setOpacity(grid.pos(4, 4, 4), 15);
        StarlightSkyLightPropagator propagator = new StarlightSkyLightPropagator();
        propagator.propagateIncrease(grid, grid.pos(4, WORLD_TOP, 4), 15);
        // The engine seeds every open column, not just the changed one.
        propagator.propagateIncrease(grid, grid.pos(5, WORLD_TOP, 4), 15);

        assertEquals(0, grid.getLight(grid.pos(4, 4, 4)), "roof");
        assertEquals(14, grid.getLight(grid.pos(4, 3, 4)), "light routes around the roof");
        assertEquals(15, grid.getLight(grid.pos(5, 4, 4)), "open neighbour column");
    }

    private static void testRoofedColumnIsRestoredWhenOpened() {
        Grid grid = new Grid();
        // Isolate the column so the roof is the only way light can leave it.
        grid.linearOnly = true;
        long roof = grid.pos(4, 4, 4);
        StarlightSkyLightPropagator propagator = new StarlightSkyLightPropagator();
        propagator.propagateIncrease(grid, grid.pos(4, WORLD_TOP, 4), 15);

        // Place the roof: the engine drops the position's old level.
        grid.setOpacity(roof, 15);
        propagator.propagateDecrease(grid, roof, 15);
        assertEquals(0, grid.getLight(roof), "roof");
        assertEquals(0, grid.getLight(grid.pos(4, 0, 4)), "roofed column");
        assertEquals(15, grid.getLight(grid.pos(4, 5, 4)), "above the roof");

        // Remove the roof: the engine re-seeds the now exposed position.
        grid.setOpacity(roof, 0);
        propagator.propagateIncrease(grid, roof, 15);
        assertEquals(15, grid.getLight(grid.pos(4, 0, 4)), "restored column");
        assertEquals(15, grid.getLight(roof), "restored roof position");
    }

    private static void testPartialOpacity() {
        Grid grid = new Grid();
        grid.setOpacity(grid.pos(4, 4, 4), 1);
        StarlightSkyLightPropagator propagator = new StarlightSkyLightPropagator();
        propagator.propagateIncrease(grid, grid.pos(4, WORLD_TOP, 4), 15);

        assertEquals(14, grid.getLight(grid.pos(4, 4, 4)), "attenuating block");
        assertEquals(13, grid.getLight(grid.pos(4, 3, 4)), "below attenuating block");
    }

    /**
     * Compares randomized column decreases with an independent one-dimensional
     * reference. The column only propagates vertically, which keeps the
     * reference small while still exercising direct sky, full-strength
     * downward transfer, and opacity.
     */
    private static void testRandomizedDecreaseAgainstReference() {
        Random random = new Random(0x5C4FL);
        final int height = 16;

        for (int trial = 0; trial < 200; ++trial) {
            Grid grid = new Grid();
            grid.linearOnly = true;
            grid.height = height;
            StarlightSkyLightPropagator propagator = new StarlightSkyLightPropagator();

            for (int y = 0; y < height; ++y) {
                int opacity = random.nextInt(6) == 0 ? 15 : random.nextInt(3);
                grid.setOpacity(grid.pos(0, y, 0), opacity);
            }

            int top = height - 1;
            // Direct sky above the column contributes level 15; the top cell
            // receives it attenuated by its own opacity, exactly as the real
            // engine seeds an open column.
            int seed = transfer(15, StarlightSkyLightPropagator.DIRECTION_DOWN,
                    grid.getOpacity(grid.pos(0, top, 0)));
            if (seed > 0) {
                propagator.propagateIncrease(grid, grid.pos(0, top, 0), seed);
            }

            int[] expected = solveColumnReference(grid, height);
            for (int y = 0; y < height; ++y) {
                assertEquals(expected[y], grid.getLight(grid.pos(0, y, 0)),
                        "initial trial " + trial + " at y=" + y);
            }

            int changedY = random.nextInt(height);
            long changed = grid.pos(0, changedY, 0);
            int oldLight = grid.getLight(changed);
            if (oldLight == 0) {
                continue;
            }

            int opacity = grid.getOpacity(changed);
            grid.setOpacity(changed, opacity == 15 ? 0 : 15);
            propagator.propagateDecrease(grid, changed, oldLight);

            int[] after = solveColumnReference(grid, height);
            for (int y = 0; y < height; ++y) {
                assertEquals(after[y], grid.getLight(grid.pos(0, y, 0)),
                        "decrease trial " + trial + " at y=" + y);
            }
        }
    }

    private static int[] solveColumnReference(Grid grid, int height) {
        int[] light = new int[height];

        boolean changed;
        do {
            changed = false;
            for (int y = 0; y < height; ++y) {
                int opacity = grid.getOpacity(grid.pos(0, y, 0));
                if (opacity >= 15) {
                    continue;
                }
                if (y + 1 < height) {
                    int candidate = transfer(light[y + 1],
                            StarlightSkyLightPropagator.DIRECTION_DOWN, opacity);
                    if (candidate > light[y]) {
                        light[y] = candidate;
                        changed = true;
                    }
                } else {
                    // Implicit level-15 sky layer above the column.
                    int candidate = transfer(15,
                            StarlightSkyLightPropagator.DIRECTION_DOWN, opacity);
                    if (candidate > light[y]) {
                        light[y] = candidate;
                        changed = true;
                    }
                }
                if (y - 1 >= 0) {
                    int candidate = transfer(light[y - 1],
                            StarlightSkyLightPropagator.DIRECTION_UP, opacity);
                    if (candidate > light[y]) {
                        light[y] = candidate;
                        changed = true;
                    }
                }
            }
        } while (changed);
        return light;
    }

    private static int transfer(int light, int direction, int opacity) {
        return StarlightSkyLightPropagator.propagate(light, direction, opacity);
    }

    private static final class Grid implements StarlightSkyLightPropagator.Access {
        private final Map<Long, Integer> lights = new HashMap<Long, Integer>();
        private final Map<Long, Integer> opacities = new HashMap<Long, Integer>();
        private boolean linearOnly;
        private int height = WORLD_TOP + 1;

        long pos(int x, int y, int z) {
            return ((long) (x + COORDINATE_OFFSET) << 42)
                    | ((long) (y + COORDINATE_OFFSET) << 21)
                    | (z + COORDINATE_OFFSET);
        }

        public int getLight(long position) {
            Integer value = this.lights.get(position);
            return value == null ? 0 : value;
        }

        public void setLight(long position, int light) {
            this.lights.put(position, light);
        }

        public int getOpacity(long position) {
            Integer value = this.opacities.get(position);
            return value == null ? 0 : value;
        }

        void setOpacity(long position, int opacity) {
            this.opacities.put(position, opacity);
        }

        public long getNeighbor(long position, int direction) {
            int x = (int) ((position >> 42) & 0x1fffff) - COORDINATE_OFFSET;
            int y = (int) ((position >> 21) & 0x1fffff) - COORDINATE_OFFSET;
            int z = (int) (position & 0x1fffff) - COORDINATE_OFFSET;
            switch (direction) {
                case StarlightSkyLightPropagator.DIRECTION_DOWN: --y; break;
                case StarlightSkyLightPropagator.DIRECTION_UP: ++y; break;
                case StarlightSkyLightPropagator.DIRECTION_NORTH: --z; break;
                case StarlightSkyLightPropagator.DIRECTION_SOUTH: ++z; break;
                case StarlightSkyLightPropagator.DIRECTION_WEST: --x; break;
                case StarlightSkyLightPropagator.DIRECTION_EAST: ++x; break;
                default: throw new IllegalArgumentException("Unknown direction");
            }
            return pos(x, y, z);
        }

        public boolean canPropagate(long fromPosition, long toPosition, int direction) {
            // Keep the simulated field bounded vertically; without this an
            // open column carries level 15 downwards forever.
            int targetY = (int) ((toPosition >> 21) & 0x1fffff) - COORDINATE_OFFSET;
            if (targetY < 0 || targetY >= this.height) {
                return false;
            }
            return !this.linearOnly
                    || direction == StarlightSkyLightPropagator.DIRECTION_DOWN
                    || direction == StarlightSkyLightPropagator.DIRECTION_UP;
        }

        public boolean isSkyExposed(long position) {
            int x = (int) ((position >> 42) & 0x1fffff) - COORDINATE_OFFSET;
            int y = (int) ((position >> 21) & 0x1fffff) - COORDINATE_OFFSET;
            int z = (int) (position & 0x1fffff) - COORDINATE_OFFSET;
            if (this.getOpacity(position) != 0) {
                return false;
            }
            for (int currentY = y + 1; currentY <= this.height; ++currentY) {
                if (this.getOpacity(pos(x, currentY, z)) != 0) {
                    return false;
                }
            }
            return true;
        }
    }

    private static void assertEquals(int expected, int actual, String label) {
        if (expected != actual) {
            throw new AssertionError(label + ": expected " + expected + " but got " + actual);
        }
    }
}
