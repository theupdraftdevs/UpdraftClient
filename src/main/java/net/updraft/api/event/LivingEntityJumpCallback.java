package net.updraft.api.event;

/**
 * Called immediately before a LivingEntity performs its jump.
 *
 * @return false to cancel the jump, true to allow it.
 */
@FunctionalInterface
public interface LivingEntityJumpCallback {
    boolean onJump(LivingEntityJumpContext context);
}
