package net.minecraft.world.lighting.starlight;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** Dependency-free tests for the isolated block-light increase kernel. */
public final class StarlightBlockLightPropagatorTest {
    private static final int COORDINATE_OFFSET = 1 << 20;

    private StarlightBlockLightPropagatorTest() {
    }

    public static void main(String[] args) {
        testOpenAirFalloff();
        testOpaqueWall();
        testAttenuatingBlock();
        testDoesNotLowerExistingLight();
        testRepropagateExistingLight();
        testInvalidSourceLevel();
        testSourceRemoval();
        testAlternateSourceRestoration();
        testRandomizedDecreaseAgainstReference();
        System.out.println("StarlightBlockLightPropagator: all tests passed");
    }

    private static void testOpenAirFalloff() {
        Grid grid = new Grid();
        int processed = new StarlightBlockLightPropagator()
                .propagateIncrease(grid, grid.pos(4, 4, 4), 15);
        assertEquals(15, grid.getLight(grid.pos(4, 4, 4)), "source");
        assertEquals(14, grid.getLight(grid.pos(5, 4, 4)), "one block away");
        assertEquals(13, grid.getLight(grid.pos(6, 4, 4)), "two blocks away");
        assertEquals(12, grid.getLight(grid.pos(7, 4, 4)), "three blocks away");
        assertTrue(processed > 0, "source should be processed");
    }

    private static void testOpaqueWall() {
        Grid grid = new Grid();
        grid.setOpacity(grid.pos(5, 4, 4), 15);
        new StarlightBlockLightPropagator().propagateIncrease(grid, grid.pos(4, 4, 4), 15);
        assertEquals(0, grid.getLight(grid.pos(5, 4, 4)), "opaque block");
        assertEquals(11, grid.getLight(grid.pos(6, 4, 4)), "light routes around wall");
    }

    private static void testAttenuatingBlock() {
        Grid grid = new Grid();
        grid.setOpacity(grid.pos(5, 4, 4), 3);
        new StarlightBlockLightPropagator().propagateIncrease(grid, grid.pos(4, 4, 4), 15);
        assertEquals(12, grid.getLight(grid.pos(5, 4, 4)), "opacity three");
        assertEquals(11, grid.getLight(grid.pos(6, 4, 4)), "light after attenuating block");
    }

    private static void testDoesNotLowerExistingLight() {
        Grid grid = new Grid();
        grid.setLight(grid.pos(5, 4, 4), 12);
        new StarlightBlockLightPropagator().propagateIncrease(grid, grid.pos(4, 4, 4), 10);
        assertEquals(12, grid.getLight(grid.pos(5, 4, 4)), "existing brighter light");
    }

    private static void testRepropagateExistingLight() {
        Grid grid = new Grid();
        long position = grid.pos(4, 4, 4);
        grid.setLight(position, 10);

        int processed = new StarlightBlockLightPropagator().propagateFrom(grid, position);
        assertEquals(9, grid.getLight(grid.pos(5, 4, 4)), "existing light should flow outward");
        assertTrue(processed > 0, "existing light should be processed");
    }

    private static void testSourceRemoval() {
        Grid grid = new Grid();
        long source = grid.pos(4, 4, 4);
        grid.setEmission(source, 15);
        StarlightBlockLightPropagator propagator = new StarlightBlockLightPropagator();
        propagator.propagateIncrease(grid, source, 15);
        grid.setEmission(source, 0);
        int processed = propagator.propagateDecrease(grid, source, 15);
        assertEquals(0, grid.getLight(source), "removed source");
        assertEquals(0, grid.getLight(grid.pos(5, 4, 4)), "light after source removal");
        assertTrue(processed > 0, "decrease should process affected positions");
    }

    private static void testAlternateSourceRestoration() {
        Grid grid = new Grid();
        long left = grid.pos(0, 4, 4);
        long right = grid.pos(8, 4, 4);
        grid.setEmission(left, 15);
        grid.setEmission(right, 15);
        StarlightBlockLightPropagator propagator = new StarlightBlockLightPropagator();
        propagator.propagateIncrease(grid, left, 15);
        propagator.propagateIncrease(grid, right, 15);

        grid.setEmission(left, 0);
        propagator.propagateDecrease(grid, left, 15);

        assertEquals(7, grid.getLight(left), "remaining source still reaches removed source position");
        assertEquals(15, grid.getLight(right), "remaining right source");
        assertEquals(11, grid.getLight(grid.pos(4, 4, 4)), "light restored from alternate source");
    }

    /**
     * Compares randomized source decreases with an independent 1D fixed-point
     * solver. Restricting connectivity to a line keeps the reference simple
     * while still exercising overlapping emitters and different opacities.
     */
    private static void testRandomizedDecreaseAgainstReference() {
        Random random = new Random(0x51A7L);
        final int length = 32;

        for (int trial = 0; trial < 200; ++trial) {
            Grid grid = new Grid();
            grid.linearOnly = true;
            StarlightBlockLightPropagator propagator = new StarlightBlockLightPropagator();
            int[] emissions = new int[length];

            for (int x = 0; x < length; ++x) {
                int opacity = random.nextInt(8) == 0 ? 15 : random.nextInt(5);
                grid.setOpacity(grid.pos(x, 0, 0), opacity);
            }

            int sourceCount = 2 + random.nextInt(4);
            for (int i = 0; i < sourceCount; ++i) {
                int x = random.nextInt(length);
                int emission = 5 + random.nextInt(11);
                emissions[x] = Math.max(emissions[x], emission);
            }

            for (int x = 0; x < length; ++x) {
                if (emissions[x] > 0) {
                    long source = grid.pos(x, 0, 0);
                    grid.setEmission(source, emissions[x]);
                    propagator.propagateIncrease(grid, source, emissions[x]);
                }
            }

            int[] initialExpected = solveLinearReference(grid, emissions, length);
            for (int x = 0; x < length; ++x) {
                assertEquals(initialExpected[x], grid.getLight(grid.pos(x, 0, 0)),
                        "random increase trial " + trial + " at x=" + x);
            }

            int selected;
            do {
                selected = random.nextInt(length);
            } while (emissions[selected] == 0);

            long changedPosition = grid.pos(selected, 0, 0);
            int oldEmission = emissions[selected];
            int oldLight = grid.getLight(changedPosition);
            emissions[selected] = random.nextInt(emissions[selected]);
            grid.setEmission(changedPosition, emissions[selected]);
            propagator.propagateDecrease(grid, changedPosition, oldLight);

            int[] expected = solveLinearReference(grid, emissions, length);
            for (int x = 0; x < length; ++x) {
                int actual = grid.getLight(grid.pos(x, 0, 0));
                if (expected[x] != actual) {
                    StringBuilder details = new StringBuilder();
                    for (int i = 0; i < length; ++i) {
                        if (i > 0) details.append(',');
                        details.append(emissions[i]).append('/').append(grid.getOpacity(grid.pos(i, 0, 0)))
                                .append('/').append(grid.getLight(grid.pos(i, 0, 0)));
                    }
                    throw new AssertionError("random decrease trial " + trial + " at x=" + x
                            + ": expected " + expected[x] + " but got " + actual
                            + " (selected=" + selected + ", oldEmission=" + oldEmission
                            + ", oldLight=" + oldLight
                            + ", emission/opacity/actual by x: " + details + ")");
                }
            }
        }
    }

    private static int[] solveLinearReference(Grid grid, int[] emissions, int length) {
        int[] light = new int[length];
        System.arraycopy(emissions, 0, light, 0, length);
        boolean changed;
        do {
            changed = false;
            for (int x = 0; x < length; ++x) {
                if (light[x] <= 1) {
                    continue;
                }
                for (int direction = -1; direction <= 1; direction += 2) {
                    int neighbor = x + direction;
                    if (neighbor < 0 || neighbor >= length) {
                        continue;
                    }
                    int opacity = grid.getOpacity(grid.pos(neighbor, 0, 0));
                    if (opacity >= 15) {
                        continue;
                    }
                    int candidate = light[x] - Math.max(1, opacity);
                    if (candidate > light[neighbor]) {
                        light[neighbor] = candidate;
                        changed = true;
                    }
                }
            }
        } while (changed);
        return light;
    }

    private static void testInvalidSourceLevel() {
        final Grid grid = new Grid();
        try {
            new StarlightBlockLightPropagator().propagateIncrease(grid, grid.pos(4, 4, 4), 16);
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("source light above 15 must be rejected");
    }

    private static final class Grid implements StarlightBlockLightPropagator.Access {
        private final Map<Long, Integer> lights = new HashMap<Long, Integer>();
        private final Map<Long, Integer> opacities = new HashMap<Long, Integer>();
        private final Map<Long, Integer> emissions = new HashMap<Long, Integer>();
        private boolean linearOnly;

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

        public int getEmission(long position) {
            Integer value = this.emissions.get(position);
            return value == null ? 0 : value;
        }

        void setEmission(long position, int emission) {
            this.emissions.put(position, emission);
        }

        public long getNeighbor(long position, int direction) {
            int x = (int) ((position >> 42) & 0x1fffff) - COORDINATE_OFFSET;
            int y = (int) ((position >> 21) & 0x1fffff) - COORDINATE_OFFSET;
            int z = (int) (position & 0x1fffff) - COORDINATE_OFFSET;
            switch (direction) {
                case 0: --x; break;
                case 1: ++x; break;
                case 2: --y; break;
                case 3: ++y; break;
                case 4: --z; break;
                case 5: ++z; break;
                default: throw new IllegalArgumentException("Unknown direction");
            }
            return pos(x, y, z);
        }

        public boolean canPropagate(long fromPosition, long toPosition, int direction) {
            return !this.linearOnly || direction == 0 || direction == 1;
        }
    }

    private static void assertEquals(int expected, int actual, String label) {
        if (expected != actual) {
            throw new AssertionError(label + ": expected " + expected + " but got " + actual);
        }
    }

    private static void assertTrue(boolean condition, String label) {
        if (!condition) {
            throw new AssertionError(label);
        }
    }
}
