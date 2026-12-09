package net.minecraft.item;

/** Compile-time stand-in for Minecraft 1.14's Item. */
public class Item {
    public Item(Settings settings) {
    }

    public static class Settings {
        public Settings() {
        }

        public Settings group(ItemGroup group) {
            return this;
        }

        public Settings maxCount(int count) {
            return this;
        }

        public Settings maxDamage(int damage) {
            return this;
        }

        public Settings maxDamageIfAbsent(int damage) {
            return this;
        }

        public Settings rarity(Rarity rarity) {
            return this;
        }

        public Settings recipeRemainder(Item item) {
            return this;
        }
    }

    public enum Rarity {
        COMMON,
        UNCOMMON,
        RARE,
        EPIC
    }
}
