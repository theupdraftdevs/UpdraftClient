package net.minecraft.world.lighting;

/** Runs every Minecraft-backed Starlight parity harness. */
public final class StarlightLightingParitySuite {
    private StarlightLightingParitySuite() {
    }

    public static void main(String[] args) throws Exception {
        StarlightBlockLightParityTest.main(args);
        StarlightSkyLightParityTest.main(args);
        ChunkDistanceGraphLevelCountTest.main(args);
        System.out.println("Starlight lighting parity suite: all tests passed");
    }
}
