package dev.rlcraft.extreme.core.config;

/** Thrown when a configuration file cannot be parsed; carries a Vietnamese, admin-friendly message. */
public final class ConfigLoadException extends Exception {

    private final String fileName;

    public ConfigLoadException(String fileName, String message, Throwable cause) {
        super(fileName + ": " + message, cause);
        this.fileName = fileName;
    }

    public String fileName() {
        return fileName;
    }
}
