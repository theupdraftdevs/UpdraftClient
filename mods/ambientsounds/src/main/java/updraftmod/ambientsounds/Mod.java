package updraftmod.ambientsounds;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SimpleSound;
import net.minecraft.client.mod.ClientMod;
import net.minecraft.client.mod.ClientModEvents;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.SoundEvents;

import java.util.Random;

/**
 * AmbientSounds port.
 *
 * <p>Every one to three minutes it plays a quiet, positioned ambience track:
 * the underwater loop while submerged, otherwise cave ambience in the dark.
 * The delay is randomised so the sound never becomes predictable.
 */
public final class Mod implements ClientMod {
    private static final Random RANDOM = new Random();

    public void onInitializeClient() {
        ClientModEvents.registerTick("ambientsounds", new ClientModEvents.TickListener() {
            private int countdown = 900;

            public void onClientTick(Minecraft mc) {
                if (mc.player == null || mc.world == null || mc.gameSettings.hideGUI) {
                    return;
                }
                if (--this.countdown > 0) {
                    return;
                }
                this.countdown = 1200 + RANDOM.nextInt(2400);
                PlayerEntity player = mc.player;
                boolean underwater = player.areEyesInFluid(FluidTags.WATER);
                SoundEvent event = underwater ? SoundEvents.AMBIENT_UNDERWATER_LOOP : SoundEvents.AMBIENT_CAVE;
                float volume = underwater ? 0.35F : 0.25F;
                float pitch = 0.8F + RANDOM.nextFloat() * 0.35F;
                try {
                    mc.getSoundHandler().play(new SimpleSound(event, SoundCategory.AMBIENT, volume, pitch,
                            (float) player.posX, (float) player.posY, (float) player.posZ));
                } catch (Throwable ignored) {
                }
            }
        });
    }
}
