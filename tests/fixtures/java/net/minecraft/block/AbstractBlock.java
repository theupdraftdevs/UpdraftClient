package net.minecraft.block;

/** Compile-time stand-in for Minecraft 1.14's AbstractBlock.Settings. */
public class AbstractBlock {
    public static class Settings {
        public Settings() {
        }

        public Settings strength(float hardness, float resistance) {
            return this;
        }

        public Settings hardness(float hardness) {
            return this;
        }

        public Settings resistance(float resistance) {
            return this;
        }
    }
}
