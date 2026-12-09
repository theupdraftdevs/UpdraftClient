package fixtures.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.util.Identifier;
import net.minecraft.util.registry.Registry;

/**
 * Exercises the Fabric compatibility surface that simple client mods use:
 * loader metadata, identifiers, the item registry and the HUD render event.
 */
public final class FabricApiMod implements ClientModInitializer {
    public static final Identifier RUBY_ID = new Identifier("updraft", "ruby");
    public static Item ruby;

    @Override
    public void onInitializeClient() {
        FabricLoader loader = FabricLoader.getInstance();
        FabricApiCounter.loaderSeen = loader.isModLoaded("fabricloader") && loader.isModLoaded("minecraft");
        FabricApiCounter.gameVersion = loader.getGameVersion();
        FabricApiCounter.modCount = loader.getAllMods().size();

        ModContainer container = loader.getModContainer("fabricloader").orElse(null);
        if (container != null) {
            FabricApiCounter.loaderVersion = container.getVersion().getFriendlyString();
        }

        ruby = Registry.register(Registry.ITEM, RUBY_ID,
            new Item(new Item.Settings().group(ItemGroup.MATERIALS).maxCount(16)));
        FabricApiCounter.registered = Registry.ITEM.containsId(RUBY_ID);
        FabricApiCounter.registryRoundTrip = RUBY_ID.equals(Registry.ITEM.getId(ruby));

        HudRenderCallback.EVENT.register((matrixStack, tickDelta) -> FabricApiCounter.hudTicks++);
    }
}
