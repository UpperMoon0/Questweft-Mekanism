package dev.nstut.questweft.mekanism;

import org.junit.Test;
import static mekanism.common.block.states.BlockStateBasic.BasicBlock.*;
import static mekanism.common.block.states.BlockStateMachine.MachineBlock.*;
import static org.junit.Assert.*;

public class BlockFiltersTest {
    @Test public void nonMekanismFamiliesCannotProvideMachineReadings() {
        for (String name : new String[]{"machine_active", "miner_active", "factory_lanes",
                "matrix_formed", "evaporation_height", "boiler_rate"})
            assertFalse(name, BlockFilters.accepts(name, null, null));
    }

    @Test public void metadataFamiliesContainDifferentTileClasses() {
        assertTrue(BlockFilters.accepts("machine_active", MACHINE_BLOCK_2, null));
        assertFalse(BlockFilters.accepts("machine_active", MACHINE_BLOCK_3, null));
        assertTrue(BlockFilters.accepts("factory_usage", MACHINE_BLOCK_1, null));
        assertFalse(BlockFilters.accepts("factory_usage", MACHINE_BLOCK_2, null));
        assertTrue(BlockFilters.accepts("evaporation_height", null, BASIC_BLOCK_1));
        assertTrue(BlockFilters.accepts("matrix_formed", null, BASIC_BLOCK_2));
        assertFalse(BlockFilters.accepts("matrix_energy", null, BASIC_BLOCK_1));
        assertTrue(BlockFilters.accepts("boiler_rate", null, BASIC_BLOCK_2));
    }
}
