package dev.rlcraft.extreme.core.util;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Weighted random selector used by drop tables, dungeon loot and event picking. */
public final class WeightedRandom<T> {

    private final List<Entry<T>> entries = new ArrayList<>();
    private double totalWeight;

    public void add(T value, double weight) {
        if (value == null || weight <= 0) {
            return;
        }
        entries.add(new Entry<>(value, weight));
        totalWeight += weight;
    }

    public boolean isEmpty() {
        return entries.isEmpty() || totalWeight <= 0;
    }

    public T pick() {
        if (isEmpty()) {
            return null;
        }
        double roll = ThreadLocalRandom.current().nextDouble() * totalWeight;
        double acc = 0;
        for (Entry<T> entry : entries) {
            acc += entry.weight;
            if (roll <= acc) {
                return entry.value;
            }
        }
        return entries.getLast().value;
    }

    public int size() {
        return entries.size();
    }

    private record Entry<T>(T value, double weight) {
    }
}
