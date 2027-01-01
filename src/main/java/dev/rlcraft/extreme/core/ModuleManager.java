package dev.rlcraft.extreme.core;

import dev.rlcraft.extreme.RLCraftPlugin;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Level;
import java.util.stream.Collectors;

/**
 * Registers modules in dependency order, enables those switched on in {@code modules:},
 * disables in reverse order and re-applies toggles on reload.
 */
public final class ModuleManager {

    private final RLCraftPlugin plugin;
    private final Map<String, Module> modules = new LinkedHashMap<>();
    private final Map<String, String> failures = new LinkedHashMap<>();

    public ModuleManager(RLCraftPlugin plugin) {
        this.plugin = plugin;
    }

    /** Registers every built-in module. Order matters: providers before consumers. */
    public void registerDefaults() {
        ModuleCatalog.createAll(plugin).forEach(this::register);
    }

    public void register(Module module) {
        if (modules.containsKey(module.id())) {
            throw new IllegalStateException("Module trùng id: " + module.id());
        }
        modules.put(module.id(), module);
    }

    public void enableConfigured() {
        for (Module module : modules.values()) {
            if (wanted(module)) {
                enable(module);
            }
        }
    }

    public void applyReload() {
        List<Module> ordered = new ArrayList<>(modules.values());
        List<Module> reversed = new ArrayList<>(ordered);
        Collections.reverse(reversed);
        for (Module module : reversed) {
            if (module.isEnabled() && !wanted(module)) {
                module.disable();
                plugin.getLogger().info("Đã tắt module " + module.id() + " theo cấu hình.");
            }
        }
        for (Module module : ordered) {
            if (!wanted(module)) {
                continue;
            }
            if (module.isEnabled()) {
                module.reload();
            } else {
                enable(module);
            }
        }
    }

    public void disableAll() {
        List<Module> reversed = new ArrayList<>(modules.values());
        Collections.reverse(reversed);
        for (Module module : reversed) {
            module.disable();
        }
    }

    private void enable(Module module) {
        try {
            module.enable();
            failures.remove(module.id());
        } catch (Throwable t) {
            failures.put(module.id(), String.valueOf(t.getMessage()));
            plugin.getLogger().log(Level.SEVERE, "Không thể bật module '" + module.id()
                    + "'. Các module khác vẫn hoạt động bình thường.", t);
        }
    }

    private boolean wanted(Module module) {
        FileConfiguration config = plugin.configs().bundle().main();
        return config.getBoolean("modules." + module.id(), true);
    }

    public Optional<Module> get(String id) {
        return Optional.ofNullable(modules.get(id));
    }

    public Collection<Module> all() {
        return Collections.unmodifiableCollection(modules.values());
    }

    public Map<String, String> failures() {
        return Collections.unmodifiableMap(failures);
    }

    public boolean isEnabled(String id) {
        Module module = modules.get(id);
        return module != null && module.isEnabled();
    }

    public String enabledSummary() {
        if (modules.isEmpty()) {
            return "(chưa có module gameplay)";
        }
        return modules.values().stream()
                .map(m -> m.id() + (m.isEnabled() ? "✔" : "✘"))
                .collect(Collectors.joining(" "));
    }
}
