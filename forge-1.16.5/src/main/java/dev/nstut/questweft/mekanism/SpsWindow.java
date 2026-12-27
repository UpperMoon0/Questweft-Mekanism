package dev.nstut.questweft.mekanism;

/** One exact server-second of committed SPS tank transactions, shared by all ports. */
public final class SpsWindow {
    public interface Source {
        SpsWindow questweft$window();
    }

    private final long[] inputs = new long[20];
    private final long[] outputs = new long[20];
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

    public long read(long now, boolean production) {
        if (samples < inputs.length || now != last) return -1;
        long sum = 0;
        for (long value : production ? outputs : inputs) {
            if (value < 0 || value > Long.MAX_VALUE - sum) return -1;
            sum += value;
        }
        return sum;
    }
}
