package dev.nstut.questweft.mekanism;

import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MeasurementsTest {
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
