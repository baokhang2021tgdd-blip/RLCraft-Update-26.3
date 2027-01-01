package dev.rlcraft.extreme.core.task;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Wraps runnables so one failing iteration never kills a repeating task, and logs repeated failures
 * with a rate limit (full stack trace first, then one summary per minute) to avoid console spam.
 */
public final class SafeRunner {

    private static final long SUMMARY_INTERVAL_MS = 60_000L;
    private static final Map<String, Failure> FAILURES = new ConcurrentHashMap<>();

    private SafeRunner() {
    }

    public static Runnable wrap(Logger logger, String owner, Runnable runnable) {
        return () -> {
            try {
                runnable.run();
            } catch (Throwable t) {
                report(logger, owner, t);
            }
        };
    }

    public static void report(Logger logger, String owner, Throwable t) {
        String key = owner + '|' + t.getClass().getName();
        Failure failure = FAILURES.computeIfAbsent(key, k -> new Failure());
        long now = System.currentTimeMillis();
        int count = failure.count.incrementAndGet();
        if (count == 1) {
            failure.lastLog = now;
            logger.log(Level.WARNING, "[" + owner + "] Lỗi trong tác vụ (sẽ tiếp tục chạy): " + t, t);
        } else if (now - failure.lastLog > SUMMARY_INTERVAL_MS) {
            failure.lastLog = now;
            logger.warning("[" + owner + "] Lỗi lặp lại " + count + " lần: " + t);
        }
    }

    private static final class Failure {
        private final AtomicInteger count = new AtomicInteger();
        private volatile long lastLog;
    }
}
