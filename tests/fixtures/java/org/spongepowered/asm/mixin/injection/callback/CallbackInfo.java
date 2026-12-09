package org.spongepowered.asm.mixin.injection.callback;

public class CallbackInfo {
    public String getId() {
        return "";
    }

    public boolean isCancellable() {
        return true;
    }

    public boolean isCancelled() {
        return false;
    }

    public void cancel() {
    }
}
