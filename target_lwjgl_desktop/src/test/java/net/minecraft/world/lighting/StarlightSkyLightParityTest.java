package net.minecraft.world.lighting;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.fluid.IFluidState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.SectionPos;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.chunk.IChunkLightProvider;

/**
 * Minecraft-backed parity test for StarlightSkyLightEngine.
 *
 * The reference treats open sky above the simulated region as an implicit
 * level-15 layer and runs an independent three-dimensional fixed-point solver.
 * It covers direct sky, full-strength downward transfer, roofs, transparent
 * and partially attenuating blocks, section boundaries, and randomized edits.
 */
public final class StarlightSkyLightParityTest {
    private static final int SIZE = 16;
    private static final int SECTIONS = 2;
    private static final int HEIGHT = SIZE * SECTIONS;

    private StarlightSkyLightParityTest() {
    }

    public static void main(String[] args) throws Exception {
        Class.forName("net.minecraft.util.registry.Registry");

        FakeWorld world = new FakeWorld();
        IChunkLightProvider provider = new IChunkLightProvider() {
            public IBlockReader getChunkForLight(int chunkX, int chunkZ) {
                return world;
            }

            public IBlockReader getWorld() {
                return world;
            }
        };

        StarlightSkyLightEngine engine = new StarlightSkyLightEngine(provider);
        setup(engine);
        settle(engine);
        check(world, engine, "initial");

        long roof = new BlockPos(8, 8, 8).toLong();
        long roof2 = new BlockPos(3, 20, 12).toLong();
        long water = new BlockPos(12, 5, 4).toLong();
        long glass = new BlockPos(1, 24, 1).toLong();

        apply(world, engine, roof, Blocks.STONE, "add roof");
        apply(world, engine, water, Blocks.WATER, "add water");
        apply(world, engine, glass, Blocks.GLASS, "add glass");
        apply(world, engine, roof2, Blocks.STONE, "add upper roof");
        apply(world, engine, roof, Blocks.AIR, "remove roof");
        apply(world, engine, roof2, Blocks.AIR, "remove upper roof");
        apply(world, engine, roof2, Blocks.STONE, "restore upper roof");
        apply(world, engine, roof2, Blocks.AIR, "remove upper roof again");

        Random random = new Random(0x5C4FL);
        for (int i = 0; i < 80; ++i) {
            int x = random.nextInt(SIZE);
            int y = random.nextInt(HEIGHT);
            int z = random.nextInt(SIZE);
            int pick = random.nextInt(4);
            BlockState state = pick == 0 ? Blocks.STONE.getDefaultState()
                    : pick == 1 ? Blocks.GLASS.getDefaultState()
                    : pick == 2 ? Blocks.WATER.getDefaultState()
                    : Blocks.AIR.getDefaultState();
            apply(world, engine, new BlockPos(x, y, z).toLong(), state, "random " + i);
        }

        System.out.println("StarlightSkyLightParityTest: all tests passed");
    }

    private static void setup(LightEngine<?, ?> engine) {
        for (int sectionY = 0; sectionY < SECTIONS; ++sectionY) {
            engine.updateSectionStatus(SectionPos.of(0, sectionY, 0), false);
            engine.func_215620_a(new ChunkPos(0, 0), true);
        }
    }

    private static void settle(LightEngine<?, ?> engine) {
        for (int i = 0; i < 100000 && engine.func_215619_a(); ++i) {
            engine.tick(Integer.MAX_VALUE, true, false);
        }
        if (engine.func_215619_a()) {
            throw new AssertionError("sky light engine did not settle");
        }
    }

    private static void apply(FakeWorld world, LightEngine<?, ?> engine, long position,
                              net.minecraft.block.Block block, String label) {
        apply(world, engine, position, block.getDefaultState(), label);
    }

    private static void apply(FakeWorld world, LightEngine<?, ?> engine, long position,
                              BlockState state, String label) {
        world.set(position, state);
        engine.checkLight(BlockPos.fromLong(position));
        settle(engine);
        check(world, engine, label);
    }

    private static void check(FakeWorld world, LightEngine<?, ?> engine, String label) {
        int[] reference = solveReference(world);
        for (int y = 0; y < HEIGHT; ++y) {
            for (int z = 0; z < SIZE; ++z) {
                for (int x = 0; x < SIZE; ++x) {
                    BlockPos pos = new BlockPos(x, y, z);
                    int expected = reference[index(x, y, z)];
                    int actual = engine.getLightFor(pos);
                    if (expected != actual) {
                        throw new AssertionError(label + ": mismatch at " + pos
                                + ", expected " + expected + " but got " + actual);
                    }
                }
            }
        }
    }

    private static int[] solveReference(FakeWorld world) {
        int[] light = new int[SIZE * HEIGHT * SIZE];

        boolean changed;
        do {
            changed = false;
            for (int y = 0; y < HEIGHT; ++y) {
                for (int z = 0; z < SIZE; ++z) {
                    for (int x = 0; x < SIZE; ++x) {
                        BlockPos pos = new BlockPos(x, y, z);
                        int current = light[index(x, y, z)];
                        int opacity = world.getBlockState(pos).getOpacity(world, pos);
                        if (opacity < 15) {
                            current = Math.max(current, neighborLight(light, x - 1, y, z, opacity, false));
                            current = Math.max(current, neighborLight(light, x + 1, y, z, opacity, false));
                            current = Math.max(current, neighborLight(light, x, y - 1, z, opacity, false));
                            // Light arriving from the cell above travels down.
                            current = Math.max(current, neighborLight(light, x, y + 1, z, opacity, true));
                            current = Math.max(current, neighborLight(light, x, y, z - 1, opacity, false));
                            current = Math.max(current, neighborLight(light, x, y, z + 1, opacity, false));
                            // Implicit level-15 sky layer above the region.
                            if (y == HEIGHT - 1) {
                                current = Math.max(current,
                                        StarlightSkyLightPropagatorHelper.down(15, opacity));
                            }
                        }
                        if (current != light[index(x, y, z)]) {
                            light[index(x, y, z)] = current;
                            changed = true;
                        }
                    }
                }
            }
        } while (changed);
        return light;
    }

    private static int neighborLight(int[] light, int x, int y, int z, int targetOpacity,
                                     boolean travelsDown) {
        if (x < 0 || x >= SIZE || y < 0 || y >= HEIGHT || z < 0 || z >= SIZE) {
            return 0;
        }
        int source = light[index(x, y, z)];
        return travelsDown
                ? StarlightSkyLightPropagatorHelper.down(source, targetOpacity)
                : StarlightSkyLightPropagatorHelper.generic(source, targetOpacity);
    }

    private static int index(int x, int y, int z) {
        return (y * SIZE + z) * SIZE + x;
    }

    private static final class FakeWorld implements IBlockReader {
        private final Map<Long, BlockState> blocks = new HashMap<Long, BlockState>();

        void set(long position, BlockState state) {
            if (state.getBlock() == Blocks.AIR) {
                this.blocks.remove(position);
            } else {
                this.blocks.put(position, state);
            }
        }

        public TileEntity getTileEntity(BlockPos pos) {
            return null;
        }

        public BlockState getBlockState(BlockPos pos) {
            BlockState state = this.blocks.get(pos.toLong());
            return state == null ? Blocks.AIR.getDefaultState() : state;
        }

        public IFluidState getFluidState(BlockPos pos) {
            return this.getBlockState(pos).getFluidState();
        }
    }

    /**
     * Local mirror of the kernel's transfer rule so the reference stays
     * independent of engine storage but uses the same physical constants.
     */
    private static final class StarlightSkyLightPropagatorHelper {
        static int down(int light, int opacity) {
            if (opacity >= 15) {
                return 0;
            }
            if (light == 15 && opacity == 0) {
                return 15;
            }
            return light - Math.max(1, opacity);
        }

        static int generic(int light, int opacity) {
            if (opacity >= 15) {
                return 0;
            }
            return light - Math.max(1, opacity);
        }
    }
}
