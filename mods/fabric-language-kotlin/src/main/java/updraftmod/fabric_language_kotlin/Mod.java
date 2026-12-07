package updraftmod.fabric_language_kotlin;

import net.minecraft.client.mod.ClientMod;

/**
 * Fabric Language Kotlin port.
 *
 * Kotlin runtime; mods here are plain Java
 *
 * The original targets Minecraft 26.1 on Fabric. This client is a 1.14
 * decompile compiled ahead of time to WebAssembly, so the entry point only
 * registers the mod; see mods/README.md for the porting rules.
 */
public final class Mod implements ClientMod {

    public void onInitializeClient() {
        // Nothing to register: see the description above.
    }

}
