package dev.nstut.questweft.mekanism;

final class Quantities {
    static long whole(double joules) {
        return Double.isFinite(joules) && joules >= 0 && joules < 0x1p63 ? (long)joules : -1;
    }

    static int partial(int[] progress) {
        int count = 0;
        for (int ticks : progress) if (ticks > 0) count++;
        return count;
    }
}
