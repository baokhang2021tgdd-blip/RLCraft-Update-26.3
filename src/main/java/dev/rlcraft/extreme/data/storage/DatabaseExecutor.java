package dev.rlcraft.extreme.data.storage;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Single dedicated daemon thread for all database I/O. Keeping SQLite on one FIFO thread avoids
 * lock contention, prevents main-thread lag, and guarantees a quick quit→rejoin never reads stale data.
 */
public final class DatabaseExecutor {

    private final ExecutorService executor;
    private final Logger logger;

    public DatabaseExecutor(Logger logger) {
        this.logger = logger;
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread thread = new Thread(r, "RLCraft-DB");
            thread.setDaemon(true);
            return thread;
        });
    }

    public Future<?> submit(String description, Runnable task) {
        return executor.submit(() -> {
            try {
                task.run();
            } catch (Throwable t) {
                logger.log(Level.WARNING, "[DB] Lỗi tác vụ '" + description + "': " + t.getMessage(), t);
            }
        });
    }

    public <T> Future<T> submit(Callable<T> task) {
        return executor.submit(task);
    }

    public void shutdownAndWait(long timeoutSeconds) {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(timeoutSeconds, TimeUnit.SECONDS)) {
                logger.warning("[DB] Quá thời gian chờ (" + timeoutSeconds + "s) khi lưu dữ liệu lúc tắt plugin.");
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            executor.shutdownNow();
        }
    }
}
