package net.minecraft.util;

/** Compile-time stand-in for Minecraft 1.14's Identifier. */
public final class Identifier implements Comparable<Identifier> {
    public Identifier(String id) {
    }

    public Identifier(String namespace, String path) {
    }

    public static Identifier tryParse(String id) {
        return null;
    }

    public static Identifier of(String namespace, String path) {
        return null;
    }

    public String getNamespace() {
        return "minecraft";
    }

    public String getPath() {
        return "";
    }

    @Override
    public boolean equals(Object other) {
        return false;
    }

    @Override
    public int hashCode() {
        return 0;
    }

    @Override
    public String toString() {
        return "";
    }

    @Override
    public int compareTo(Identifier other) {
        return 0;
    }
}
