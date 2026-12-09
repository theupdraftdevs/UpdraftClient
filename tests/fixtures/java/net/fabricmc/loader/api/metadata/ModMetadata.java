package net.fabricmc.loader.api.metadata;

import java.util.Collection;

import net.fabricmc.loader.api.Version;

/** Compile-time stand-in for Fabric mod metadata. */
public interface ModMetadata {
    String getId();

    String getName();

    Version getVersion();

    String getDescription();

    Collection<?> getAuthors();

    ModType getType();
}
