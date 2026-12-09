package net.minecraft.util.registry;

import net.minecraft.util.Identifier;

/** Compile-time stand-in for Minecraft 1.14's registry. */
public abstract class Registry<T> implements Iterable<T> {
    public static final Registry<Object> ITEM = null;
    public static final Registry<Object> BLOCK = null;
    public static final Registry<Object> SOUND_EVENT = null;
    public static final Registry<Object> ENTITY_TYPE = null;
    public static final Registry<Object> PARTICLE_TYPE = null;

    public static <T> T register(Registry<? super T> registry, Identifier id, T entry) {
        return entry;
    }

    public abstract T get(Identifier id);

    public abstract Identifier getId(T value);

    public abstract boolean containsId(Identifier id);
}
