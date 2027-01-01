package dev.rlcraft.extreme.core.task;

import dev.rlcraft.extreme.RLCraftPlugin;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Scheduler wrapper that records which owner (module id) created each task so it can be cancelled
 * when the module is disabled. Every runnable is wrapped by {@link SafeRunner}.
 */
public final class TaskService {

    private final RLCraftPlugin plugin;
    private final Map<String, Set<BukkitTask>> tasks = new ConcurrentHashMap<>();

    public TaskService(RLCraftPlugin plugin) {
        this.plugin = plugin;
    }

    public BukkitTask repeat(String owner, long delayTicks, long periodTicks, Runnable runnable) {
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin,
                SafeRunner.wrap(plugin.getLogger(), owner, runnable), Math.max(0, delayTicks), Math.max(1, periodTicks));
        track(owner, task);
        return task;
    }

    public BukkitTask later(String owner, long delayTicks, Runnable runnable) {
        AtomicReference<BukkitTask> ref = new AtomicReference<>();
        Runnable wrapped = SafeRunner.wrap(plugin.getLogger(), owner, runnable);
        BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            try {
                wrapped.run();
            } finally {
                untrack(owner, ref.get());
            }
        }, Math.max(0, delayTicks));
        ref.set(task);
        track(owner, task);
        return task;
    }

    /** Runs on the main thread (immediately if already on it). Used to hop back from async callbacks. */
    public void sync(Runnable runnable) {
        if (!plugin.isEnabled()) {
            return;
        }
        if (Bukkit.isPrimaryThread()) {
            SafeRunner.wrap(plugin.getLogger(), "sync", runnable).run();
        } else {
            Bukkit.getScheduler().runTask(plugin, SafeRunner.wrap(plugin.getLogger(), "sync", runnable));
        }
    }

    private void track(String owner, BukkitTask task) {
        tasks.computeIfAbsent(owner, key -> ConcurrentHashMap.newKeySet()).add(task);
    }

    private void untrack(String owner, BukkitTask task) {
        if (task == null) {
            return;
        }
        Set<BukkitTask> set = tasks.get(owner);
        if (set != null) {
            set.remove(task);
        }
    }

    public void cancelOwner(String owner) {
        Set<BukkitTask> set = tasks.remove(owner);
        if (set != null) {
            set.forEach(BukkitTask::cancel);
        }
    }

    public int count(String owner) {
        Set<BukkitTask> set = tasks.get(owner);
        if (set == null) {
            return 0;
        }
        set.removeIf(BukkitTask::isCancelled);
        return set.size();
    }

    public int totalCount() {
        int total = 0;
        for (String owner : tasks.keySet()) {
            total += count(owner);
        }
        return total;
    }

    public void cancelAll() {
        tasks.values().forEach(set -> set.forEach(BukkitTask::cancel));
        tasks.clear();
        Bukkit.getScheduler().cancelTasks(plugin);
    }
}
