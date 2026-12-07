package net.minecraft.client.mod;

/**
 * Entry point for an Updraft-native client feature module.
 *
 * These modules are compiled into the client and use explicit Updraft hooks.
 * This interface is not Fabric's ClientModInitializer and does not provide
 * Fabric Loader compatibility.
 */
public interface ClientMod {

    void onInitializeClient();

}
