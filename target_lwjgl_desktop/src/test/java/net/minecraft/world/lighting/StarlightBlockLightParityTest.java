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
import net.minecraft.world.chunk.NibbleArray;

/**
 * Minecraft-backed parity test for StarlightBlockLightEngine.
 *
 * The reference is an independent fixed-point solver over a mutable fake
 * world. It covers source placement/removal, opaque and transparent blocks,
 * all six directions, section boundaries, and randomized edits.
 */
public final class StarlightBlockLightParityTest {
    private static final int SIZE = 16;
    private static final int SECTIONS = 2;

    private StarlightBlockLightParityTest() {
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

        StarlightBlockLightEngine engine = new StarlightBlockLightEngine(provider);
        setup(engine);
        settle(engine);
        check(world, engine, "initial");

        long source = new BlockPos(8, 8, 8).toLong();
        long source2 = new BlockPos(3, 8, 12).toLong();
        long wall = new BlockPos(9, 8, 8).toLong();
        long glass = new BlockPos(7, 8, 8).toLong();

        apply(world, engine, source, Blocks.GLOWSTONE, "add source");
        apply(world, engine, wall, Blocks.STONE, "add wall");
        apply(world, engine, glass, Blocks.GLASS, "add glass");
        apply(world, engine, source2, Blocks.GLOWSTONE, "add second source");
        apply(world, engine, source, Blocks.AIR, "remove first source");
        apply(world, engine, wall, Blocks.AIR, "remove wall");
        apply(world, engine, wall, Blocks.STONE, "restore wall");
        apply(world, engine, wall, Blocks.AIR, "remove wall again");

        Random random = new Random(0x51A7L);
        for (int i = 0; i < 80; ++i) {
            int x = random.nextInt(SIZE);
            int y = random.nextInt(SIZE * SECTIONS);
            int z = random.nextInt(SIZE);
            int pick = random.nextInt(4);
            BlockState state = pick == 0 ? Blocks.GLOWSTONE.getDefaultState()
                    : pick == 1 ? Blocks.STONE.getDefaultState()
                    : pick == 2 ? Blocks.GLASS.getDefaultState()
                    : Blocks.AIR.getDefaultState();
            apply(world, engine, new BlockPos(x, y, z).toLong(), state, "random " + i);
        }

        System.out.println("StarlightBlockLightParityTest: all tests passed");
    }

    private static void setup(LightEngine<?, ?> engine) {
        for (int sectionY = 0; sectionY < SECTIONS; ++sectionY) {
            engine.updateSectionStatus(SectionPos.of(0, sectionY, 0), false);
            engine.func_215620_a(new ChunkPos(0, 0), true);
        }
    }

    private static void settle(LightEngine<?, ?> engine) {
        for (int i = 0; i < 100000 && engine.func_215619_a(); ++i) {
            engine.tick(Integer.MAX_VALUE, false, true);
        }
        if (engine.func_215619_a()) {
            throw new AssertionError("light engine did not settle");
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
        for (int y = 0; y < SIZE * SECTIONS; ++y) {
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
        int[] light = new int[SIZE * SIZE * SECTIONS * SIZE];
        for (int y = 0; y < SIZE * SECTIONS; ++y) {
            for (int z = 0; z < SIZE; ++z) {
                for (int x = 0; x < SIZE; ++x) {
                    light[index(x, y, z)] = world.getBlockState(new BlockPos(x, y, z)).getLightValue();
                }
            }
        }

        boolean changed;
        do {
            changed = false;
            for (int y = 0; y < SIZE * SECTIONS; ++y) {
                for (int z = 0; z < SIZE; ++z) {
                    for (int x = 0; x < SIZE; ++x) {
                        BlockPos pos = new BlockPos(x, y, z);
                        int current = light[index(x, y, z)];
                        int opacity = world.getBlockState(pos).getOpacity(world, pos);
                        if (opacity < 15) {
                            current = Math.max(current, neighborLight(light, x - 1, y, z, opacity));
                            current = Math.max(current, neighborLight(light, x + 1, y, z, opacity));
                            current = Math.max(current, neighborLight(light, x, y - 1, z, opacity));
                            current = Math.max(current, neighborLight(light, x, y + 1, z, opacity));
                            current = Math.max(current, neighborLight(light, x, y, z - 1, opacity));
                            current = Math.max(current, neighborLight(light, x, y, z + 1, opacity));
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

    private static int neighborLight(int[] light, int x, int y, int z, int targetOpacity) {
        if (x < 0 || x >= SIZE || y < 0 || y >= SIZE * SECTIONS || z < 0 || z >= SIZE) {
            return 0;
        }
        return light[index(x, y, z)] - Math.max(1, targetOpacity);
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
}
