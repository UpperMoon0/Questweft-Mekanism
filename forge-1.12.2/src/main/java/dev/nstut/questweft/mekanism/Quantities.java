package dev.nstut.questweft.mekanism;

final class Quantities {
    static boolean committed(int consumed, int required, int inserted, int expected) {
        return required > 0 && expected > 0 && consumed == required && inserted == expected;
    }

    static boolean secondary(int previous, int current, int expected) {
        return previous >= 0 && expected > 0 && current - previous == expected;
    }

    static long whole(double joules) {
        return Double.isFinite(joules) && joules >= 0 && joules < 0x1p63 ? (long)joules : -1;
    }

    // Use the configured FE multiplier without truncating large matrices to the int transfer API.
    static long forgeCapacity(double joules, double ratio, boolean disabled) {
        return disabled || ratio <= 0 ? -1 : whole(joules * ratio);
    }

    static int partial(int[] progress) {
        int count = 0;
        for (int ticks : progress) if (ticks > 0) count++;
        return count;
    }
}
