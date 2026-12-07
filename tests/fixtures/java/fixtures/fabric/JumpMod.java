package fixtures.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.updraft.api.event.LivingEntityJumpContext;
import net.updraft.api.event.UpdraftEvents;

public final class JumpMod implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        UpdraftEvents.LIVING_ENTITY_JUMP.register((LivingEntityJumpContext context) -> {
            JumpCounter.calls++;
            JumpCounter.lastEntityId = context.getEntityId();
            JumpCounter.lastX = context.getX();
            JumpCounter.lastSprinting = context.isSprinting();
            return false;
        });
    }
}
