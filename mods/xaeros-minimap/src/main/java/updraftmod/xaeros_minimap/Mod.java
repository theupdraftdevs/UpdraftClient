package updraftmod.xaeros_minimap;

import net.minecraft.client.mod.ClientMod;

/**
 * Xaero's Minimap port.
 *
 * Waypoints are built in; the minimap is not ported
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
