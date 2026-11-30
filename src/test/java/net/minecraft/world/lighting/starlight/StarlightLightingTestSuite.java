package net.minecraft.world.lighting.starlight;

/** Runs all dependency-free Starlight lighting regression tests. */
public final class StarlightLightingTestSuite {
    private StarlightLightingTestSuite() {
    }

    public static void main(String[] args) {
        StarlightLightQueueTest.main(args);
        StarlightBlockLightPropagatorTest.main(args);
        StarlightSkyLightPropagatorTest.main(args);
        System.out.println("Starlight lighting suite: all tests passed");
    }
}
