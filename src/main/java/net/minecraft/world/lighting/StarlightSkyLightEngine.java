package net.minecraft.world.lighting;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.block.BlockState;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.SectionPos;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.IChunkLightProvider;
import net.minecraft.world.chunk.NibbleArray;
import net.minecraft.world.lighting.starlight.StarlightSkyLightPropagator;

/**
 * Starlight sky-light engine for Minecraft 1.14.
 *
 * Direct sky light and propagation are owned by
 * {@link StarlightSkyLightPropagator}. The existing SkyLightStorage keeps its
 * section lifecycle, heightmap bookkeeping, copy-on-write snapshots, and
 * packet-facing data, so this engine can replace the vanilla sky engine
 * without changing the storage contract.
 *
 * Sections are seeded when they become active. Open columns receive level 15
 * at their highest reached position and the kernel carries it downwards
 * without loss; light that crosses section or chunk seams is re-propagated
 * from the adjacent lit boundary.
 */
public final class StarlightSkyLightEngine extends LightEngine<SkyLightStorage.StorageMap, SkyLightStorage> {
    private static final Direction[] DIRECTIONS = Direction.values();

    private static final int UPDATE_REFRESH = 0;
    private static final int UPDATE_INCREASE = 1;
    private static final int UPDATE_DECREASE = 2;

    private static final int WORLD_HEIGHT = 4096;

    private final StarlightSkyLightPropagator propagator = new StarlightSkyLightPropagator();
    private final LongArrayList updateQueue = new LongArrayList();
    private int updateQueueHead;
    private final Long2IntOpenHashMap pendingUpdates = new Long2IntOpenHashMap();
    private final LongOpenHashSet pendingPositions = new LongOpenHashSet();
    private final LongOpenHashSet pendingSections = new LongOpenHashSet();
    private final StarlightSkyLightPropagator.Access access = new SkyAccess();

    public StarlightSkyLightEngine(IChunkLightProvider chunkProvider) {
        super(chunkProvider, LightType.SKY, new SkyLightStorage(chunkProvider));
        this.pendingUpdates.defaultReturnValue(-1);
    }

    @Override
    public boolean func_215619_a() {
        return this.updateQueueHead < this.updateQueue.size()
                || !this.pendingPositions.isEmpty()
                || !this.pendingSections.isEmpty()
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

        if (!this.pendingSections.isEmpty()) {
            this.seedPendingSections();
        }

        if (!this.pendingPositions.isEmpty() && toUpdateCount > 0) {
            toUpdateCount = this.processPendingUpdates(toUpdateCount);
        }

        this.storage.updateAndNotify();
        return toUpdateCount;
    }

    @Override
    public void updateSectionStatus(SectionPos pos, boolean isEmpty) {
        long section = pos.asLong();
        boolean hadSection = this.storage.hasSection(section);
        super.updateSectionStatus(pos, isEmpty);
        if (!isEmpty && (!hadSection || !this.pendingSections.contains(section))) {
            this.pendingSections.add(section);
        }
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

        if (fromPos == Long.MAX_VALUE) {
            // The storage schedules a sky column top; a refresh re-checks
            // exposure and seeds level 15 when the column is still open.
            this.enqueue(UPDATE_REFRESH, toPos, 0);
            return;
        }

        int fromLight = this.access.getLight(fromPos);
        if (fromLight > 1) {
            this.enqueue(UPDATE_INCREASE, fromPos, fromLight);
        }
        this.enqueue(UPDATE_REFRESH, toPos, 0);
    }

    @Override
    protected int getLevel(long pos) {
        if (pos == Long.MAX_VALUE) {
            return 0;
        }
        return 15 - this.access.getLight(pos);
    }

    @Override
    protected void setLevel(long pos, int level) {
        if (pos != Long.MAX_VALUE) {
            this.access.setLight(pos, 15 - level);
        }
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
                this.propagator.propagateDecrease(this.access, position, value);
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

        if (this.access.isSkyExposed(position)) {
            this.propagator.propagateIncrease(this.access, position, 15);
            return;
        }

        int current = this.access.getLight(position);
        if (current > 0) {
            this.propagator.propagateDecrease(this.access, position, current);
        }
    }

    /**
     * Seeds sections that have just become active. Each column is seeded from
     * the top down while it stays open to the sky, then light from adjacent
     * loaded sections is re-propagated across every seam.
     */
    private void seedPendingSections() {
        LongIterator iterator = this.pendingSections.iterator();
        while (iterator.hasNext()) {
            long section = iterator.nextLong();
            if (this.storage.hasSection(section)) {
                this.seedSection(section);
            }
        }
        this.pendingSections.clear();
    }

    private void seedSection(long section) {
        int sectionX = SectionPos.extractX(section);
        int sectionY = SectionPos.extractY(section);
        int sectionZ = SectionPos.extractZ(section);
        int baseX = SectionPos.toWorld(sectionX);
        int baseY = SectionPos.toWorld(sectionY);
        int baseZ = SectionPos.toWorld(sectionZ);
        int topY = baseY + 15;

        for (int x = 0; x < 16; ++x) {
            for (int z = 0; z < 16; ++z) {
                boolean exposed = this.isOpenAbove(baseX + x, topY + 1, baseZ + z);
                for (int y = topY; y >= baseY && exposed; --y) {
                    long position = BlockPos.pack(baseX + x, y, baseZ + z);
                    if (this.access.getOpacity(position) != 0) {
                        exposed = false;
                    } else if (this.access.getLight(position) < 15) {
                        this.propagator.propagateIncrease(this.access, position, 15);
                    }
                }
            }
        }

        // Light can enter the new section across any of its six faces. Re-run
        // the existing boundary light so it flows into the newly loaded cells.
        for (int x = 0; x < 16; ++x) {
            for (int z = 0; z < 16; ++z) {
                for (int y = 0; y < 16; ++y) {
                    long position = BlockPos.pack(baseX + x, baseY + y, baseZ + z);
                    boolean onFace = x == 0 || x == 15 || y == 0 || y == 15 || z == 0 || z == 15;
                    if (!onFace) {
                        continue;
                    }

                    for (int direction = 0; direction < 6; ++direction) {
                        long neighbor = this.access.getNeighbor(position, direction);
                        if (SectionPos.worldToSection(neighbor) == section) {
                            continue;
                        }
                        int light = this.access.getLight(neighbor);
                        if (light > 1) {
                            this.propagator.propagateFrom(this.access, neighbor);
                        }
                    }
                }
            }
        }
    }

    /** True when every loaded position at or above {@code y} is transparent. */
    private boolean isOpenAbove(int x, int y, int z) {
        for (int currentY = y; currentY < WORLD_HEIGHT; ++currentY) {
            long position = BlockPos.pack(x, currentY, z);
            if (!this.storage.hasSection(SectionPos.worldToSection(position))) {
                // Nothing loaded above: the column continues into open sky.
                return true;
            }
            if (this.access.getOpacity(position) != 0) {
                return false;
            }
        }
        return true;
    }

    private void enqueue(int type, long position, int value) {
        int encoded = (type << 4) | (value & 15);
        if (this.pendingUpdates.put(position, encoded) == -1) {
            this.pendingPositions.add(position);
            this.updateQueue.add(position);
        }
    }

    /** True when sky light reaches this position without attenuation. */
    private boolean isSkyExposed(long position) {
        if (this.access.getOpacity(position) != 0) {
            return false;
        }

        int y = BlockPos.unpackY(position);
        int x = BlockPos.unpackX(position);
        int z = BlockPos.unpackZ(position);
        return this.isOpenAbove(x, y + 1, z);
    }

    @Override
    protected int getEdgeLevel(long startPos, long endPos, int startLevel) {
        // Section seeding is handled by the kernel; this value is only read by
        // the legacy graph scheduling paths, which this engine bypasses.
        if (startPos == Long.MAX_VALUE) {
            return 0;
        }
        return startLevel;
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

    private final class SkyAccess implements StarlightSkyLightPropagator.Access {
        public int getLight(long position) {
            long section = SectionPos.worldToSection(position);
            NibbleArray data = StarlightSkyLightEngine.this.storage.getArray(section, true);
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
            if (StarlightSkyLightEngine.this.storage.getArray(section, true) == null) {
                return;
            }
            StarlightSkyLightEngine.this.storage.setLight(position, light);
        }

        public int getOpacity(long position) {
            StarlightSkyLightEngine.this.getBlockAndOpacity(position);
            return StarlightSkyLightEngine.this.pendingOpacity;
        }

        public long getNeighbor(long position, int direction) {
            return BlockPos.offset(position, DIRECTIONS[direction]);
        }

        public boolean canPropagate(long fromPosition, long toPosition, int direction) {
            BlockState destinationState = StarlightSkyLightEngine.this.getBlockAndOpacity(toPosition);
            int opacity = StarlightSkyLightEngine.this.pendingOpacity;
            if (opacity >= 15) {
                return false;
            }

            BlockState sourceState = StarlightSkyLightEngine.this.getBlockAndOpacity(fromPosition);
            if (destinationState.isSolid() && destinationState.func_215691_g()
                    && sourceState.isSolid() && sourceState.func_215691_g()) {
                return false;
            }

            Direction face = DIRECTIONS[direction];
            VoxelShape sourceShape = StarlightSkyLightEngine.this.getVoxelShape(sourceState, fromPosition, face);
            VoxelShape destinationShape = StarlightSkyLightEngine.this.getVoxelShape(
                    destinationState, toPosition, face.getOpposite());
            return !VoxelShapes.func_223416_b(sourceShape, destinationShape);
        }

        public boolean isSkyExposed(long position) {
            return StarlightSkyLightEngine.this.isSkyExposed(position);
        }
    }
}
