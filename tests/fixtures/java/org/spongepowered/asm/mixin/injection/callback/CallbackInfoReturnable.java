package org.spongepowered.asm.mixin.injection.callback;

public class CallbackInfoReturnable<R> extends CallbackInfo {
    public void setReturnValue(R value) {
    }

    public R getReturnValue() {
        return null;
    }

    public void setReturnValueZ(boolean value) {
    }

    public boolean getReturnValueZ() {
        return false;
    }

    public void setReturnValueI(int value) {
    }

    public int getReturnValueI() {
        return 0;
    }

    public void setReturnValueJ(long value) {
    }

    public long getReturnValueJ() {
        return 0L;
    }

    public void setReturnValueF(float value) {
    }

    public float getReturnValueF() {
        return 0.0F;
    }

    public void setReturnValueD(double value) {
    }

    public double getReturnValueD() {
        return 0.0D;
    }
}
