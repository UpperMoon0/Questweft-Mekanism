package dev.nstut.questweft.mekanism;

import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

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

    @Test void absentEmptyAndOverflowAreDistinct() {
        assertEquals(-1, Measurements.total(Collections.<Long>emptyList(), Long::longValue));
        assertEquals(0, Measurements.total(Arrays.asList(0L, 0L), Long::longValue));
        assertEquals(3550, Measurements.total(Arrays.asList(1550L, 2000L), Long::longValue));
        assertEquals(-1, Measurements.total(Arrays.asList(Long.MAX_VALUE, 1L), Long::longValue));
    }

    @Test void partialAndOverflowingBatchesAreRejected() {
        assertTrue(Measurements.exactBatch(6, 2, 3));
        assertFalse(Measurements.exactBatch(5, 2, 3));
        assertFalse(Measurements.exactBatch(0, 1, 0));
        assertFalse(Measurements.exactBatch(-2, Integer.MAX_VALUE, 2));
    }

    @Test void realFactoryHasBooleanLaneState() throws Exception {
        Class<?> factory = Class.forName("mekanism.common.tile.factory.TileEntityFactory", false, getClass().getClassLoader());
        assertEquals(boolean[].class, factory.getDeclaredField("activeStates").getType());
        assertEquals(2, Measurements.activeLanes(new boolean[]{true, false, true}));
        assertEquals(0, Measurements.activeLanes(new boolean[9]));
    }
}
