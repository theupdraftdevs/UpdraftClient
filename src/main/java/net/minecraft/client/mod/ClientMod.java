package net.minecraft.client.mod;

/**
 * Entry point for a build-time client mod.
 *
 * This intentionally mirrors Fabric's ClientModInitializer shape, but the mod is
 * compiled into the client bundle instead of being loaded from a JAR. See
 * mods/README.md for the porting rules.
 */
public interface ClientMod {

    void onInitializeClient();

}
