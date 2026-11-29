package net.minecraft.world.lighting.starlight;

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
import net.minecraft.world.lighting.BlockLightStorage;
import net.minecraft.world.lighting.LightEngine;

/**
 * Starlight-oriented block-light engine for Minecraft 1.14.
 *
 * This first runtime-independent implementation deliberately preserves the
 * vanilla 1.14 edge rules. The scheduler is supplied by the queue-backed
 * LevelBasedGraph; storage remains the existing copy-on-write block storage.
 */
public final class StarlightBlockLightEngine extends LightEngine<BlockLightStorage.StorageMap, BlockLightStorage> {
    private static final Direction[] DIRECTIONS = Direction.values();
    private final BlockPos.MutableBlockPos scratchPos = new BlockPos.MutableBlockPos();

    public StarlightBlockLightEngine(IChunkLightProvider chunkProvider) {
        super(chunkProvider, LightType.BLOCK, new BlockLightStorage(chunkProvider));
    }

    private int getLightValue(long worldPos) {
        int x = BlockPos.unpackX(worldPos);
        int y = BlockPos.unpackY(worldPos);
        int z = BlockPos.unpackZ(worldPos);
        IBlockReader reader = this.chunkProvider.getChunkForLight(x >> 4, z >> 4);
        return reader != null ? reader.getLightValue(this.scratchPos.setPos(x, y, z)) : 0;
    }

    protected int getEdgeLevel(long startPos, long endPos, int startLevel) {
        if (endPos == Long.MAX_VALUE) {
            return 15;
        }
        if (startPos == Long.MAX_VALUE) {
            return startLevel + 15 - this.getLightValue(endPos);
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

    protected void notifyNeighbors(long pos, int level, boolean isDecreasing) {
        long section = SectionPos.worldToSection(pos);
        for (Direction direction : DIRECTIONS) {
            long neighbor = BlockPos.offset(pos, direction);
            long neighborSection = SectionPos.worldToSection(neighbor);
            if (section == neighborSection || this.storage.hasSection(neighborSection)) {
                this.propagateLevel(pos, neighbor, level, isDecreasing);
            }
        }
    }

    protected int computeLevel(long pos, long excludedSourcePos, int level) {
        int result = level;
        if (excludedSourcePos != Long.MAX_VALUE) {
            int emittedLevel = this.getEdgeLevel(Long.MAX_VALUE, pos, 0);
            if (result > emittedLevel) {
                result = emittedLevel;
            }
            if (result == 0) {
                return 0;
            }
        }

        long section = SectionPos.worldToSection(pos);
        NibbleArray sectionData = this.storage.getArray(section, true);

        for (Direction direction : DIRECTIONS) {
            long neighbor = BlockPos.offset(pos, direction);
            if (neighbor == excludedSourcePos) {
                continue;
            }

            long neighborSection = SectionPos.worldToSection(neighbor);
            NibbleArray neighborData = section == neighborSection
                    ? sectionData : this.storage.getArray(neighborSection, true);

            if (neighborData != null) {
                int candidate = this.getEdgeLevel(neighbor, pos, this.getLevelFromArray(neighborData, neighbor));
                if (result > candidate) {
                    result = candidate;
                }
                if (result == 0) {
                    return 0;
                }
            }
        }

        return result;
    }

    public void func_215623_a(BlockPos pos, int lightLevel) {
        this.storage.processAllLevelUpdates();
        this.scheduleUpdate(Long.MAX_VALUE, pos.toLong(), 15 - lightLevel, true);
    }
}
