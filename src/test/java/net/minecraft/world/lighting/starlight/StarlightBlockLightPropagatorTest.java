package net.minecraft.world.lighting.starlight;

import java.util.HashMap;
import java.util.Map;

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
        testInvalidSourceLevel();
        testSourceRemoval();
        testAlternateSourceRestoration();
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
            return true;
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
