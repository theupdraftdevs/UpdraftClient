package net.minecraft.world.lighting;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.block.BlockState;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.SectionPos;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.IChunkLightProvider;
import net.minecraft.world.chunk.NibbleArray;
import net.minecraft.world.lighting.starlight.StarlightBlockLightPropagator;

/**
 * Starlight-oriented block-light engine for Minecraft 1.14.
 *
 * Changes are applied through the Starlight propagation kernel. The
 * existing BlockLightStorage, copy-on-write snapshots, section lifecycle, and
 * packet-facing data remain authoritative, so this engine can replace the
 * vanilla block-light engine without changing the storage contract.
 */
public final class StarlightBlockLightEngine extends LightEngine<BlockLightStorage.StorageMap, BlockLightStorage> {
    private static final Direction[] DIRECTIONS = Direction.values();

    private static final int UPDATE_REFRESH = 0;
    private static final int UPDATE_INCREASE = 1;
    private static final int UPDATE_DECREASE = 2;

    private final StarlightBlockLightPropagator propagator = new StarlightBlockLightPropagator();
    private final LongArrayList updateQueue = new LongArrayList();
    private int updateQueueHead;
    private final Long2IntOpenHashMap pendingUpdates = new Long2IntOpenHashMap();
    private final LongOpenHashSet pendingPositions = new LongOpenHashSet();
    private final StarlightBlockLightPropagator.Access access = new BlockAccess();

    public StarlightBlockLightEngine(IChunkLightProvider chunkProvider) {
        super(chunkProvider, LightType.BLOCK, new BlockLightStorage(chunkProvider));
        this.pendingUpdates.defaultReturnValue(-1);
    }

    @Override
    public boolean func_215619_a() {
        return this.updateQueueHead < this.updateQueue.size()
                || !this.pendingPositions.isEmpty()
                || super.func_215619_a();
    }

    @Override
    public int tick(int toUpdateCount, boolean updateSkyLight, boolean updateBlockLight) {
        if (this.storage.needsUpdate()) {
            toUpdateCount = this.storage.processUpdates(toUpdateCount);
            if (toUpdateCount == 0) {
                this.storage.updateAndNotify();
                return toUpdateCount;
            }
        }

        this.storage.updateSections(this, updateSkyLight, updateBlockLight);

        if (!this.pendingPositions.isEmpty() && toUpdateCount > 0) {
            toUpdateCount = this.processPendingUpdates(toUpdateCount);
        }

        this.storage.updateAndNotify();
        return toUpdateCount;
    }

    @Override
    public void checkLight(BlockPos worldPos) {
        this.storage.processAllLevelUpdates();
        long position = worldPos.toLong();
        if (!this.storage.hasSection(SectionPos.worldToSection(position))) {
            return;
        }

        this.enqueue(UPDATE_REFRESH, position, 0);
    }

    @Override
    public void func_215623_a(BlockPos pos, int lightLevel) {
        this.storage.processAllLevelUpdates();
        if (lightLevel < 0 || lightLevel > 15) {
            return;
        }

        long position = pos.toLong();
        if (!this.storage.hasSection(SectionPos.worldToSection(position))) {
            return;
        }

        int current = this.access.getLight(position);
        if (lightLevel > current) {
            this.enqueue(UPDATE_INCREASE, position, lightLevel);
        } else if (lightLevel < current) {
            this.enqueue(UPDATE_DECREASE, position, current);
        }
    }

    @Override
    protected void scheduleUpdate(long worldPos) {
        this.storage.processAllLevelUpdates();
        if (this.storage.hasSection(SectionPos.worldToSection(worldPos))) {
            this.enqueue(UPDATE_REFRESH, worldPos, 0);
        }
    }

    @Override
    protected void scheduleUpdate(long fromPos, long toPos, int newLevel, boolean isDecreasing) {
        if (toPos == Long.MAX_VALUE) {
            return;
        }
        if (!this.storage.hasSection(SectionPos.worldToSection(toPos))) {
            return;
        }

        int targetLight = 15 - clampLevel(newLevel);
        if (fromPos == Long.MAX_VALUE) {
            int current = this.access.getLight(toPos);
            if (targetLight > current) {
                this.enqueue(UPDATE_INCREASE, toPos, targetLight);
            } else if (targetLight < current) {
                this.enqueue(UPDATE_DECREASE, toPos, current);
            }
            return;
        }

        if (isDecreasing) {
            int current = this.access.getLight(toPos);
            if (current > 0) {
                this.enqueue(UPDATE_DECREASE, toPos, current);
            }
            return;
        }

        int fromLight = this.access.getLight(fromPos);
        if (fromLight > 1) {
            this.enqueue(UPDATE_INCREASE, fromPos, fromLight);
        }
        this.enqueue(UPDATE_REFRESH, toPos, 0);
    }

    @Override
    protected void cancelUpdate(long positionIn) {
        this.pendingUpdates.remove(positionIn);
        this.pendingPositions.remove(positionIn);
    }

    private int processPendingUpdates(int budget) {
        while (budget > 0 && this.updateQueueHead < this.updateQueue.size()) {
            long position = this.updateQueue.getLong(this.updateQueueHead++);
            int encoded = this.pendingUpdates.remove(position);
            if (encoded == -1) {
                continue;
            }

            --budget;
            this.pendingPositions.remove(position);
            int type = encoded >>> 4;
            int value = encoded & 15;

            if (type == UPDATE_INCREASE) {
                if (this.access.getLight(position) >= value) {
                    this.propagator.propagateFrom(this.access, position);
                } else {
                    this.propagator.propagateIncrease(this.access, position, value);
                }
            } else if (type == UPDATE_DECREASE) {
                this.decrease(position, value);
            } else {
                this.refresh(position);
            }
        }
        if (this.updateQueueHead >= this.updateQueue.size()) {
            this.updateQueue.clear();
            this.updateQueueHead = 0;
        }
        return budget;
    }

    private void refresh(long position) {
        if (!this.storage.hasSection(SectionPos.worldToSection(position))) {
            return;
        }

        int current = this.access.getLight(position);
        int emission = this.access.getEmission(position);
        if (emission > current) {
            this.propagator.propagateIncrease(this.access, position, emission);
        } else if (current > 0) {
            this.decrease(position, current);
        } else {
            // A block was removed without changing this position's light. Let
            // the lit neighbours flow into the newly transparent cell.
            for (Direction direction : DIRECTIONS) {
                long neighbor = BlockPos.offset(position, direction);
                int neighborLight = this.access.getLight(neighbor);
                if (neighborLight > 1) {
                    this.propagator.propagateFrom(this.access, neighbor);
                }
            }
        }
    }

    private void decrease(long position, int oldLight) {
        if (oldLight <= 0) {
            return;
        }

        this.propagator.propagateDecrease(this.access, position, oldLight);
        for (Direction direction : DIRECTIONS) {
            long neighbor = BlockPos.offset(position, direction);
            if (!this.storage.hasSection(SectionPos.worldToSection(neighbor))) {
                continue;
            }

            int neighborLight = this.access.getLight(neighbor);
            if (neighborLight > 0) {
                this.propagator.propagateDecrease(this.access, neighbor, neighborLight);
            }
        }
    }

    private void enqueue(int type, long position, int value) {
        int encoded = (type << 4) | (value & 15);
        if (this.pendingUpdates.put(position, encoded) == -1) {
            this.pendingPositions.add(position);
            this.updateQueue.add(position);
        }
    }

    private static int clampLevel(int level) {
        return level < 0 ? 0 : Math.min(level, 15);
    }

    private BlockState getBlockState(long worldPos) {
        if (worldPos == Long.MAX_VALUE) {
            return net.minecraft.block.Blocks.AIR.getDefaultState();
        }

        int x = BlockPos.unpackX(worldPos);
        int z = BlockPos.unpackZ(worldPos);
        IBlockReader reader = this.chunkProvider.getChunkForLight(x >> 4, z >> 4);
        if (reader == null) {
            return net.minecraft.block.Blocks.BEDROCK.getDefaultState();
        }

        this.scratchPos.setPos(x, BlockPos.unpackY(worldPos), z);
        return reader.getBlockState(this.scratchPos);
    }

    @Override
    protected int getEdgeLevel(long startPos, long endPos, int startLevel) {
        if (endPos == Long.MAX_VALUE) {
            return 15;
        }
        if (startPos == Long.MAX_VALUE) {
            return startLevel + 15 - this.access.getEmission(endPos);
        }
        if (startLevel >= 15) {
            return startLevel;
        }

        int dx = Integer.signum(BlockPos.unpackX(endPos) - BlockPos.unpackX(startPos));
        int dy = Integer.signum(BlockPos.unpackY(endPos) - BlockPos.unpackY(startPos));
        int dz = Integer.signum(BlockPos.unpackZ(endPos) - BlockPos.unpackZ(startPos));
        Direction direction = Direction.func_218383_a(dx, dy, dz);
        if (direction == null) {
            return 15;
        }

        BlockState destinationState = this.getBlockAndOpacity(endPos);
        int opacity = this.pendingOpacity;
        if (opacity >= 15) {
            return 15;
        }

        BlockState sourceState = this.getBlockAndOpacity(startPos);
        if (destinationState.isSolid() && destinationState.func_215691_g()
                && sourceState.isSolid() && sourceState.func_215691_g()) {
            return 15;
        }

        VoxelShape sourceShape = this.getVoxelShape(sourceState, startPos, direction);
        VoxelShape destinationShape = this.getVoxelShape(destinationState, endPos, direction.getOpposite());
        return VoxelShapes.func_223416_b(sourceShape, destinationShape)
                ? 15 : startLevel + Math.max(1, opacity);
    }

    @Override
    protected boolean isRoot(long pos) {
        return pos == Long.MAX_VALUE;
    }

    @Override
    protected void notifyNeighbors(long pos, int level, boolean isDecreasing) {
    }

    @Override
    protected int computeLevel(long pos, long excludedSourcePos, int level) {
        return level;
    }

    private final class BlockAccess implements StarlightBlockLightPropagator.Access {
        public int getLight(long position) {
            long section = SectionPos.worldToSection(position);
            NibbleArray data = StarlightBlockLightEngine.this.storage.getArray(section, true);
            if (data == null) {
                return 0;
            }
            return data.get(
                    SectionPos.mask(BlockPos.unpackX(position)),
                    SectionPos.mask(BlockPos.unpackY(position)),
                    SectionPos.mask(BlockPos.unpackZ(position)));
        }

        public void setLight(long position, int light) {
            long section = SectionPos.worldToSection(position);
            if (StarlightBlockLightEngine.this.storage.getArray(section, true) == null) {
                return;
            }
            StarlightBlockLightEngine.this.storage.setLight(position, light);
        }

        public int getOpacity(long position) {
            StarlightBlockLightEngine.this.getBlockAndOpacity(position);
            return StarlightBlockLightEngine.this.pendingOpacity;
        }

        public int getEmission(long position) {
            return StarlightBlockLightEngine.this.getBlockState(position).getLightValue();
        }

        public long getNeighbor(long position, int direction) {
            return BlockPos.offset(position, DIRECTIONS[direction]);
        }

        public boolean canPropagate(long fromPosition, long toPosition, int direction) {
            BlockState destinationState = StarlightBlockLightEngine.this.getBlockAndOpacity(toPosition);
            int opacity = StarlightBlockLightEngine.this.pendingOpacity;
            if (opacity >= 15) {
                return false;
            }

            BlockState sourceState = StarlightBlockLightEngine.this.getBlockAndOpacity(fromPosition);
            if (destinationState.isSolid() && destinationState.func_215691_g()
                    && sourceState.isSolid() && sourceState.func_215691_g()) {
                return false;
            }

            Direction face = DIRECTIONS[direction];
            VoxelShape sourceShape = StarlightBlockLightEngine.this.getVoxelShape(sourceState, fromPosition, face);
            VoxelShape destinationShape = StarlightBlockLightEngine.this.getVoxelShape(
                    destinationState, toPosition, face.getOpposite());
            return !VoxelShapes.func_223416_b(sourceShape, destinationShape);
        }
    }
}
