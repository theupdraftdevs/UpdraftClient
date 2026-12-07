package net.updraft.api.event;

public interface Event<T> {
    void register(T listener);
}
