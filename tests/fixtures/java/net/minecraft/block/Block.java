package net.minecraft.block;

import net.minecraft.sound.BlockSoundGroup;

/** Compile-time stand-in for Minecraft 1.14's Block. */
public class Block {
    public Block(Settings settings) {
    }

    public static class Settings extends AbstractBlock.Settings {
        public Settings() {
        }

        public Settings sounds(BlockSoundGroup group) {
            return this;
        }

        public Settings noCollision() {
            return this;
        }

        public Settings nonOpaque() {
            return this;
        }
    }
}
