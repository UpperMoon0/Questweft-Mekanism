package dev.nstut.questweft.mekanism;

/** One exact server-second of committed SPS tank transactions, shared by all ports. */
public final class SpsWindow {
    public interface Source {
        SpsWindow questweft$window();
    }

    private static final int WIDTH = 20;
    private final long[] inputs = new long[WIDTH + 1];
    private final long[] outputs = new long[WIDTH + 1];
    private long last;
    private int index;
    private int samples;

    public void begin(long tick) {
        if (samples > 0 && tick == last) return;
        if (tick != last + 1) samples = 0;
        last = tick;
        samples = Math.min(samples + 1, inputs.length);
        index = (index + 1) % inputs.length;
        inputs[index] = outputs[index] = 0;
    }

    public void commit(long removed, long inserted) {
        if (removed <= 0 || inserted < 0) return;
        inputs[index] += removed;
        outputs[index] += inserted;
    }

    public long committed(long tick, boolean production) {
        if (samples == 0 || tick != last) return 0;
        return production ? outputs[index] : inputs[index];
    }

    public long read(long now, boolean production) {
        // Both sides of the machine tick read [now - WIDTH, now). Exclude the open bucket.
        boolean open = last == now;
        if ((!open && last != now - 1) || samples < (open ? WIDTH + 1 : WIDTH)) return -1;
        long[] values = production ? outputs : inputs;
        long sum = 0;
        for (int i = 0; i < WIDTH; i++) {
            long value = values[(index + values.length - i - (open ? 1 : 0)) % values.length];
            if (value < 0 || value > Long.MAX_VALUE - sum) return -1;
            sum += value;
        }
        return sum;
    }
}
