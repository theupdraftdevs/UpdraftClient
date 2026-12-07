package net.updraft.api.event;

/**
 * Immutable snapshot of the entity at the point a jump is attempted.
 */
public final class LivingEntityJumpContext {
    private final int entityId;
    private final double x;
    private final double y;
    private final double z;
    private final float yaw;
    private final boolean sprinting;

    public LivingEntityJumpContext(int entityId, double x, double y, double z,
                                   float yaw, boolean sprinting) {
        this.entityId = entityId;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.sprinting = sprinting;
    }

    public int getEntityId() { return entityId; }
    public double getX() { return x; }
    public double getY() { return y; }
    public double getZ() { return z; }
    public float getYaw() { return yaw; }
    public boolean isSprinting() { return sprinting; }
}
