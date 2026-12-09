package net.fabricmc.loader.api;

import java.nio.file.Path;
import java.util.Collection;
import java.util.Optional;

/** Compile-time stand-in for Fabric Loader 0.14's FabricLoader entry point. */
public interface FabricLoader {
    static FabricLoader getInstance() {
        throw new UnsupportedOperationException("fixture stub");
    }

    boolean isModLoaded(String id);

    Optional<ModContainer> getModContainer(String id);

    Collection<ModContainer> getAllMods();

    EnvType getEnvironmentType();

    String getGameVersion();

    Path getConfigDir();

    Path getGameDir();

    Path getModsDir();

    boolean isDevelopmentEnvironment();
}
