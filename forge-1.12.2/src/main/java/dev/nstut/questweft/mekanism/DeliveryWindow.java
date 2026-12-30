package dev.nstut.questweft.mekanism;

/** Current tick plus the previous twenty completed ticks. No world or network references. */
final class DeliveryWindow {
    private final long[] tick = new long[21], count = new long[21];
    private long latest = Long.MIN_VALUE;

    private void advance(long now) {
        if (now < latest) java.util.Arrays.fill(count, 0);
        latest = now;
    }

    void add(long now, int amount) {
        advance(now);
        if (amount <= 0) return;
        int slot = (int) Math.floorMod(now, 21L);
        if (tick[slot] != now) count[slot] = 0;
        tick[slot] = now;
        count[slot] += amount;
    }

    long read(long now) {
        advance(now);
        long total = 0;
        for (int i = 0; i < tick.length; i++)
            if (tick[i] < now && tick[i] >= now - 20) total += count[i];
        return total;
    }
}
