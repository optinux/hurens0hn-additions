package dev.hurens0hn.additions.effect;

import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.config.ModConfig;

import java.util.*;

/**
 * Tracks per-player smoking cooldown and rolling tolerance window.
 * Tolerance softly scales effect durations down when puffing repeatedly in a short window.
 */
public final class ToleranceManager {
    private static final Map<UUID, Deque<Long>> HIT_HISTORY = new HashMap<>();
    private static final Map<UUID, Long> LAST_SMOKE_TICK = new HashMap<>();

    private ToleranceManager() {
    }

    public static long getRemainingCooldownTicks(UUID playerId, long serverTick) {
        ModConfig cfg = ConfigManager.get();
        if (cfg.smokeCooldownTicks <= 0) {
            return 0;
        }
        Long last = LAST_SMOKE_TICK.get(playerId);
        if (last == null) {
            return 0;
        }
        long elapsed = serverTick - last;
        return Math.max(0L, cfg.smokeCooldownTicks - elapsed);
    }

    public static float recordSmokeAndGetMultiplier(UUID playerId, long serverTick) {
        LAST_SMOKE_TICK.put(playerId, serverTick);
        ModConfig cfg = ConfigManager.get();
        if (!cfg.enableTolerance) {
            return 1.0f;
        }

        Deque<Long> deque = HIT_HISTORY.computeIfAbsent(playerId, ignored -> new ArrayDeque<>());
        pruneExpired(deque, serverTick, cfg.toleranceWindowTicks);
        int recentHits = deque.size();
        deque.addLast(serverTick);

        int capped = Math.min(recentHits, cfg.toleranceMaxStacks);
        return Math.max(0.35f, 1.0f - (0.14f * capped));
    }

    public static int reduceTolerance(UUID playerId, int stacksToRemove, long serverTick) {
        ModConfig cfg = ConfigManager.get();
        int cleared = 0;
        Deque<Long> deque = HIT_HISTORY.get(playerId);
        if (deque != null) {
            pruneExpired(deque, serverTick, cfg.toleranceWindowTicks);
            while (cleared < stacksToRemove && !deque.isEmpty()) {
                deque.removeLast();
                cleared++;
            }
            if (deque.isEmpty()) {
                HIT_HISTORY.remove(playerId);
            }
        }

        Long lastSmoke = LAST_SMOKE_TICK.get(playerId);
        if (lastSmoke != null && cfg.smokeCooldownTicks > 0) {
            long elapsed = Math.max(0L, serverTick - lastSmoke);
            long remaining = cfg.smokeCooldownTicks - elapsed;
            if (remaining > 0L) {
                long newRemaining = remaining / 2L;
                LAST_SMOKE_TICK.put(playerId, serverTick - (cfg.smokeCooldownTicks - newRemaining));
            }
        }
        return cleared;
    }

    public static void clear(UUID playerId) {
        HIT_HISTORY.remove(playerId);
        LAST_SMOKE_TICK.remove(playerId);
    }

    public static void clearAll() {
        HIT_HISTORY.clear();
        LAST_SMOKE_TICK.clear();
    }

    private static void pruneExpired(Deque<Long> deque, long now, long window) {
        while (!deque.isEmpty() && (now - deque.peekFirst()) > window) {
            deque.removeFirst();
        }
    }
}
