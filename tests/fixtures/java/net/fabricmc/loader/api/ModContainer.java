package net.fabricmc.loader.api;

import net.fabricmc.loader.api.metadata.ModMetadata;

/** Compile-time stand-in for a Fabric mod container. */
public interface ModContainer {
    ModMetadata getMetadata();

    String getId();

    String getName();

    Version getVersion();
}
