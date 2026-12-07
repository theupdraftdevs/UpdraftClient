package updraftmod.cull_fewer_leaves;

import net.minecraft.client.mod.ClientMod;

/**
 * Cull Fewer Leaves port.
 *
 * Leaf culling is not portable to this renderer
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
