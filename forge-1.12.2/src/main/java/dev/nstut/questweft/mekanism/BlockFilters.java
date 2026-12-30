package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.api.Objective;
import mekanism.common.block.BlockBasic;
import mekanism.common.block.BlockMachine;
import mekanism.common.block.states.BlockStateBasic.BasicBlock;
import mekanism.common.block.states.BlockStateMachine.MachineBlock;
import net.minecraft.block.Block;

/** A 1.12 block ID selects a metadata family. Runtime readers still check the exact tile. */
final class BlockFilters {
    private BlockFilters() {}

    static void register(String name) {
        Objective.blockFilter(LegacyMetrics.ID + ":" + name, block -> accepts(name, block),
                "Choose a compatible Mekanism block for " + name.replace('_', ' '));
    }

    private static boolean accepts(String name, Block block) {
        MachineBlock machine = block instanceof BlockMachine ? ((BlockMachine)block).getMachineBlock() : null;
        BasicBlock basic = block instanceof BlockBasic ? ((BlockBasic)block).getBasicBlock() : null;
        return accepts(name, machine, basic);
    }

    static boolean accepts(String name, MachineBlock machine, BasicBlock basic) {
        if (name.startsWith("matrix_") || name.equals("boiler_rate")) return basic == BasicBlock.BASIC_BLOCK_2;
        if (name.startsWith("evaporation_")) return basic == BasicBlock.BASIC_BLOCK_1;
        if (name.startsWith("factory_") || name.equals("miner_active")) return machine == MachineBlock.MACHINE_BLOCK_1;
        if (name.equals("machine_active"))
            return machine == MachineBlock.MACHINE_BLOCK_1 || machine == MachineBlock.MACHINE_BLOCK_2;
        return false;
    }
}
