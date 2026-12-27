package dev.nstut.questweft.mekanism;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNull;

class MeasurementsTest {
    @Test void reactorUnits() {
        assertEquals(125, Measurements.whole(0.125 * 1_000));
        assertEquals(-1, Measurements.whole(Double.POSITIVE_INFINITY));
        assertEquals(-1, Measurements.whole(-0.1));
        assertEquals(250, Measurements.whole(250.99));
    }

    @Test void spsRequiresContinuousTicksAndActualTransactions() {
        SpsWindow window = new SpsWindow();
        window.begin(1);
        window.commit(100, 1);
        assertEquals(1, window.committed(1, true));
        assertEquals(100, window.committed(1, false));
        assertEquals(0, window.committed(2, false));
        window.begin(1);
        window.commit(0, 800);
        for (int t = 2; t < 20; t++) window.begin(t);
        assertEquals(-1, window.read(19, true));
        window.begin(20);
        window.commit(50, 0);
        assertEquals(-1, window.read(20, true));
        assertEquals(150, window.read(21, false));
        assertEquals(1, window.read(21, true));
        window.begin(21);
        window.commit(20, 2);
        assertEquals(150, window.read(21, false));
        assertEquals(1, window.read(21, true));
        assertEquals(70, window.read(22, false));
        assertEquals(2, window.read(22, true));
        assertEquals(-1, window.read(23, true));
        window.begin(23);
        assertEquals(-1, window.read(23, true));
        for (int t = 24; t <= 42; t++) window.begin(t);
        assertEquals(-1, window.read(42, false));
        assertEquals(0, window.read(43, false));
        window.begin(43);
        assertEquals(0, window.read(43, true));
    }

    @Test void sharedInventoryFrequencyExcludesStaleAndUnlinkedPorts() {
        Object shared = new String("same");
        Object otherOwner = new String("same");
        java.util.Set<Object> identities = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        assertTrue(identities.add(Measurements.liveFrequency(true, shared)));
        assertFalse(identities.add(Measurements.liveFrequency(true, shared)));
        assertTrue(identities.add(Measurements.liveFrequency(true, otherOwner)));
        assertNull(Measurements.liveFrequency(false, shared));
        assertNull(Measurements.liveFrequency(true, null));
    }

    @Test void batchesRequireEveryItemAndPositiveQuantities() {
        assertTrue(Measurements.exactBatch(12, 3, 4));
        assertFalse(Measurements.exactBatch(11, 3, 4));
        assertFalse(Measurements.exactBatch(13, 3, 4));
        assertFalse(Measurements.exactBatch(0, 1, 0));
        assertFalse(Measurements.exactBatch(0, 0, 1));
        assertFalse(Measurements.exactBatch(1, -1, -1));
        assertFalse(Measurements.exactBatch(0, 65536, 65536));
    }

    @Test void parallelProcessingCountsActiveLanesOnly() {
        boolean[] states = {true, false, true, true};
        assertEquals(3, Measurements.activeLanes(states));
        states[0] = false;
        assertEquals(2, Measurements.activeLanes(states));
        assertEquals(0, Measurements.activeLanes(new boolean[9]));
    }

    @Test void distinguishMissingEmptyAndInvalidTanks() {
        assertEquals(-1, Measurements.total(List.<Long>of(), Long::longValue));
        assertEquals(0, Measurements.total(List.of(0L), Long::longValue));
        assertEquals(-1, Measurements.total(List.of(3L, -1L), Long::longValue));
    }

    @Test void totalsRejectOverflowWithoutLosingPrecision() {
        assertEquals(Long.MAX_VALUE, Measurements.total(List.of(Long.MAX_VALUE - 1, 1L), Long::longValue));
        assertEquals(-1, Measurements.total(List.of(Long.MAX_VALUE, 1L), Long::longValue));
        assertEquals(5_000_000_000L, Measurements.total(List.of(2_000_000_000L, 3_000_000_000L), Long::longValue));
    }
}
