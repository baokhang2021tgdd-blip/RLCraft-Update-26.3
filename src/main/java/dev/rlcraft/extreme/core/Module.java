package dev.rlcraft.extreme.core;

/**
 * A gameplay module that can be toggled independently from {@code config.yml -> modules.<id>}.
 */
public interface Module {

    /** Stable identifier, equal to the key in {@code modules:} and the config section name. */
    String id();

    /** Human readable name for logs / debug output. */
    String displayName();

    void enable() throws Exception;

    void disable();

    /** Called when the module stays enabled across a {@code /rlcraft reload}. */
    void reload();

    boolean isEnabled();

    /** Lines shown by {@code /rlcraft debug <module>}; must be cheap and main-thread safe. */
    java.util.List<String> debugInfo();
}
