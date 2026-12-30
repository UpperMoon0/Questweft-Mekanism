package dev.nstut.questweft.mekanism;

import org.junit.Test;
import static org.junit.Assert.*;

public class EnergyCommitTest {
    @Test public void requireEnabledFiniteConversionAndPositiveDelta() {
        assertTrue(EnergyCommit.valid(false, 0.4, 2.5, 20));
        assertTrue(EnergyCommit.valid(false, 0.25, 4, 20));
        assertFalse(EnergyCommit.valid(true, 0.4, 2.5, 20));
        for (double bad : new double[]{0, -1, Double.POSITIVE_INFINITY, Double.NaN}) {
            assertFalse(EnergyCommit.valid(false, bad, 4, 20));
            assertFalse(EnergyCommit.valid(false, 0.25, bad, 20));
            assertFalse(EnergyCommit.valid(false, 0.25, 4, bad));
        }
    }
}
