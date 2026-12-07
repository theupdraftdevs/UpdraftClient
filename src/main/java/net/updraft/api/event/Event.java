package net.updraft.api.event;

/**
 * Registration point for events exposed by the Updraft mod runtime.
 */
public interface Event<T> {
    void register(T listener);
}
