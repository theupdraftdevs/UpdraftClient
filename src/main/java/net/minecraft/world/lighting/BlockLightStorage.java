package net.minecraft.world.lighting;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.SectionPos;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.IChunkLightProvider;
import net.minecraft.world.chunk.NibbleArray;

public class BlockLightStorage extends SectionLightStorage<BlockLightStorage.StorageMap> {
    public BlockLightStorage(IChunkLightProvider p_i51300_1_) {
        super(LightType.BLOCK, p_i51300_1_, new BlockLightStorage.StorageMap(new Long2ObjectOpenHashMap<>()));
    }

    /**
     * Public bridge for the Starlight engine, which lives in a child package.
     * The underlying section lifecycle and copy-on-write implementation remain
     * owned by SectionLightStorage.
     */
    public boolean hasSection(long sectionPosIn) {
        return super.hasSection(sectionPosIn);
    }

    public NibbleArray getArray(long sectionPosIn, boolean cached) {
        return super.getArray(sectionPosIn, cached);
    }

    public void processAllLevelUpdates() {
        super.processAllLevelUpdates();
    }

    protected int getLightOrDefault(long worldPos) {
        long i = SectionPos.worldToSection(worldPos);
        NibbleArray nibblearray = this.getArray(i, false);
        return nibblearray == null ? 0 : nibblearray.get(SectionPos.mask(BlockPos.unpackX(worldPos)), SectionPos.mask(BlockPos.unpackY(worldPos)), SectionPos.mask(BlockPos.unpackZ(worldPos)));
    }

    public static final class StorageMap extends LightDataMap<BlockLightStorage.StorageMap> {
        public StorageMap(Long2ObjectOpenHashMap<NibbleArray> arrayStorage) {
            super(arrayStorage);
        }

        public BlockLightStorage.StorageMap copy() {
            return new BlockLightStorage.StorageMap(this.arrays.clone());
        }
    }
}
