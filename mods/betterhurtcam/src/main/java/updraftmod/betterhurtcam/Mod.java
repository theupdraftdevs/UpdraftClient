package updraftmod.betterhurtcam;

import net.minecraft.client.mod.ClientMod;
import net.minecraft.client.mod.ClientModEvents;

/**
 * BetterHurtCam port: halves the vanilla damage camera tilt so hits do not
 * throw the view around as much.
 */
public final class Mod implements ClientMod {

    private static final float TILT_SCALE = 0.5F;

    public void onInitializeClient() {
        ClientModEvents.registerHurtCamera("betterhurtcam", new ClientModEvents.HurtCameraListener() {
            public float getHurtCameraScale() {
                return TILT_SCALE;
            }
        });
    }

}
