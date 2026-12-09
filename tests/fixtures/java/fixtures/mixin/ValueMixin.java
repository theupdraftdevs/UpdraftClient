package fixtures.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Mixin that uses the {@code value} form of {@code @Mixin}. javac encodes the
 * class literal as a UTF-8 descriptor, which is different from the
 * {@code targets = "..."} string form used by the other fixtures.
 */
@Mixin(Minecraft.class)
public final class ValueMixin {
}
