package dev.rlcraft.extreme.core;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loose coupling between modules: a module publishes an interface while enabled, consumers look it up
 * with {@link #get(Class)} and simply skip the interaction when the provider module is disabled.
 */
public final class ServiceRegistry {

    private final Map<Class<?>, Object> services = new ConcurrentHashMap<>();

    public <T> void register(Class<T> type, T implementation) {
        services.put(type, type.cast(implementation));
    }

    public void unregister(Class<?> type) {
        services.remove(type);
    }

    public <T> Optional<T> get(Class<T> type) {
        Object service = services.get(type);
        return service == null ? Optional.empty() : Optional.of(type.cast(service));
    }

    public boolean has(Class<?> type) {
        return services.containsKey(type);
    }

    public void clear() {
        services.clear();
    }

    public int size() {
        return services.size();
    }
}
