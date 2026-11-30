package net.minecraft.world.lighting;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkDistanceGraph;

/**
 * Regression test for level-based graphs that use more buckets than the
 * sixteen light levels, such as the chunk-ticket distance graph.
 *
 * These graphs used to be rejected by LevelBasedGraph because the queue was
 * hardcoded to sixteen buckets, which crashed server startup while loading
 * worlds.
 */
public final class ChunkDistanceGraphLevelCountTest {
    private static final int LEVEL_COUNT = 35;
    private static final int UNLOADED_LEVEL = LEVEL_COUNT - 1;
    private static final long SOURCE = ChunkPos.asLong(0, 0);

    private ChunkDistanceGraphLevelCountTest() {
    }

    public static void main(String[] args) {
        TestGraph graph = new TestGraph();
        graph.updateSourceLevel(SOURCE, 0, false);
        while (graph.hasPendingUpdates()) {
            graph.processUpdates(1024);
        }

        assertLevel(graph, SOURCE, 0, "source");
        assertLevel(graph, ChunkPos.asLong(1, 0), 1, "neighbor");
        // The former sixteen-bucket limit must not truncate propagation.
        assertLevel(graph, ChunkPos.asLong(20, 0), 20, "level above fifteen");
        assertLevel(graph, ChunkPos.asLong(LEVEL_COUNT - 1, 0), LEVEL_COUNT - 1, "maximum level");
        assertLevel(graph, ChunkPos.asLong(LEVEL_COUNT, 0), UNLOADED_LEVEL, "outside range");

        System.out.println("ChunkDistanceGraphLevelCountTest: all tests passed");
    }

    private static void assertLevel(TestGraph graph, long pos, int expected, String description) {
        int actual = graph.levelAt(pos);
        if (actual != expected) {
            throw new AssertionError(description + ": expected level " + expected + " but was " + actual);
        }
    }

    private static final class TestGraph extends ChunkDistanceGraph {
        private final Map<Long, Integer> levels = new HashMap<Long, Integer>();

        TestGraph() {
            super(LEVEL_COUNT, 16, 256);
        }

        protected int getSourceLevel(long pos) {
            return pos == SOURCE ? 0 : Integer.MAX_VALUE;
        }

        protected int getLevel(long pos) {
            Integer level = this.levels.get(pos);
            return level == null ? UNLOADED_LEVEL : level;
        }

        protected void setLevel(long pos, int level) {
            this.levels.put(pos, level);
        }

        boolean hasPendingUpdates() {
            return this.needsUpdate();
        }

        int levelAt(long pos) {
            return this.getLevel(pos);
        }
    }
}
