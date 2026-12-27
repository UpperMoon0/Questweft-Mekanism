package dev.nstut.questweft.mekanism;

import org.junit.Test;
import static org.junit.Assert.*;

public class QuantitiesTest {
    @Test public void requiresBothConsumptionAndOutput() {
        assertTrue(Quantities.committed(2, 2, 3, 3));
        assertFalse(Quantities.committed(0, 2, 3, 3));
        assertFalse(Quantities.committed(2, 2, 0, 3));
        assertFalse(Quantities.committed(0, 0, 0, 0));
    }

    @Test public void reportsOnlyRepresentableWholeJoules() {
        assertEquals(12, Quantities.whole(12.75));
        assertEquals(0, Quantities.whole(0));
        assertEquals(-1, Quantities.whole(-0.02));
        assertEquals(-1, Quantities.whole(Double.NaN));
        assertEquals(-1, Quantities.whole(Double.POSITIVE_INFINITY));
        assertEquals(-1, Quantities.whole(0x1p63));
    }

    @Test public void laneCountIgnoresResetCounters() {
        assertEquals(2, Quantities.partial(new int[]{0, 18, 0, 4, 0}));
        assertEquals(0, Quantities.partial(new int[]{0, 0, 0}));
    }
}
