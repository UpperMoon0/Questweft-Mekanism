package dev.nstut.questweft.mekanism;

import java.util.List;
import java.util.function.ToLongFunction;

final class Measurements {
    static long whole(double value) {
        return Double.isFinite(value) && value >= 0 && value < 0x1p63 ? (long)value : -1;
    }

    private Measurements() {}

    static Object liveFrequency(boolean active, Object frequency) {
        return active ? frequency : null;
    }

    static boolean exactBatch(int observed, int perOperation, int operations) {
        return perOperation > 0 && operations > 0 && observed == (long) perOperation * operations;
    }

    static long activeLanes(boolean[] states) {
        long count = 0;
        for (boolean active : states) {
            if (active) count++;
        }
        return count;
    }

    /** Missing containers are distinct from containers with zero stock. */
    static <T> long total(List<T> containers, ToLongFunction<T> measure) {
        if (containers.isEmpty()) return -1;
        long total = 0;
        for (T container : containers) {
            long value = measure.applyAsLong(container);
            if (value < 0) return -1;
            if (value > Long.MAX_VALUE - total) return -1;
            total += value;
        }
        return total;
    }
}
