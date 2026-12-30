package dev.nstut.questweft.mekanism;

import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.TeamData;
import mekanism.api.chemical.gas.GasStack;
import mekanism.api.chemical.infuse.InfusionStack;
import mekanism.common.inventory.slot.InputInventorySlot;
import mekanism.common.registries.MekanismBlocks;
import mekanism.common.registries.MekanismGases;
import mekanism.common.registries.MekanismInfuseTypes;
import mekanism.common.registries.MekanismItems;
import mekanism.common.tile.base.TileEntityMekanism;
import mekanism.common.tile.machine.TileEntityIsotopicCentrifuge;
import mekanism.common.tile.machine.TileEntityMetallurgicInfuser;
import mekanism.common.tile.machine.TileEntityPressurizedReactionChamber;
import mekanism.common.tile.machine.TileEntityPurificationChamber;
import mekanism.common.tile.machine.TileEntitySolarNeutronActivator;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;

import static dev.nstut.questweft.mekanism.TransferChecks.task;

final class NuclearChecks {
    private static void feed(TileEntityMekanism tile, ItemStack stack) {
        tile.getInventorySlots(null).stream().filter(InputInventorySlot.class::isInstance)
                .findFirst().orElseThrow().setStack(stack);
    }

    static void run(GameTestHelper test, TeamData owner, TeamData rival, Quest quest) {
        var waste = task(quest, 63101, "chemical_consumption", "mekanism:nuclear_waste");
        var pu = task(quest, 63102, "chemical_production", "mekanism:plutonium");
        var po = task(quest, 63103, "chemical_production", "mekanism:polonium");
        var used = task(quest, 63104, "chemical_consumption", "mekanism:plutonium");
        var spent = task(quest, 63105, "chemical_production", "mekanism:spent_nuclear_waste");
        var infusion = task(quest, 63106, "chemical_consumption", "mekanism:redstone");
        var oxygen = task(quest, 63107, "chemical_consumption", "mekanism:oxygen");
        var clumps = task(quest, 63108, "machine_output", "mekanism:clump_iron");
        var alloy = task(quest, 63109, "machine_output", "mekanism:alloy_infused");
        var pos = new BlockPos(1, 8, 1);
        test.getLevel().setDayTime(6000);
        test.setBlock(pos, MekanismBlocks.ISOTOPIC_CENTRIFUGE.getBlock().defaultBlockState());
        test.setBlock(pos.east(2), MekanismBlocks.SOLAR_NEUTRON_ACTIVATOR.getBlock().defaultBlockState());
        test.setBlock(pos.east(4), MekanismBlocks.PRESSURIZED_REACTION_CHAMBER.getBlock().defaultBlockState());
        test.setBlock(pos.south(2), MekanismBlocks.METALLURGIC_INFUSER.getBlock().defaultBlockState());
        test.setBlock(pos.south(4), MekanismBlocks.PURIFICATION_CHAMBER.getBlock().defaultBlockState());
        var centrifuge = (TileEntityIsotopicCentrifuge) test.getBlockEntity(pos);
        var activator = (TileEntitySolarNeutronActivator) test.getBlockEntity(pos.east(2));
        var prc = (TileEntityPressurizedReactionChamber) test.getBlockEntity(pos.east(4));
        var infuser = (TileEntityMetallurgicInfuser) test.getBlockEntity(pos.south(2));
        var purifier = (TileEntityPurificationChamber) test.getBlockEntity(pos.south(4));
        for (TileEntityMekanism tile : new TileEntityMekanism[]{centrifuge, activator, prc, infuser, purifier}) {
            TransferChecks.link(test.getLevel().getServer(), owner.getTeamId(), tile);
            for (var energy : tile.getEnergyContainers(null)) energy.setEnergy(energy.getMaxEnergy());
        }
        centrifuge.inputTank.setStack(new GasStack(MekanismGases.NUCLEAR_WASTE, 100));
        activator.inputTank.setStack(new GasStack(MekanismGases.NUCLEAR_WASTE, 100));
        prc.inputGasTank.setStack(new GasStack(MekanismGases.PLUTONIUM, 990));
        prc.inputFluidTank.setStack(new FluidStack(Fluids.WATER, 1000));
        feed(prc, new ItemStack(MekanismItems.FLUORITE_DUST.asItem()));
        feed(infuser, new ItemStack(Items.IRON_INGOT));
        infuser.infusionTank.setStack(new InfusionStack(MekanismInfuseTypes.REDSTONE, 10));
        feed(purifier, new ItemStack(Items.IRON_ORE));
        long[] supplied = {0};
        Runnable replenish = () -> {
            var stack = new GasStack(MekanismGases.OXYGEN, 200);
            var left = purifier.gasTank.insert(stack, mekanism.api.Action.EXECUTE, mekanism.api.AutomationType.INTERNAL);
            supplied[0] += 200 - left.getAmount();
        };
        replenish.run();
        for (int tick : new int[]{60, 120, 180}) test.runAfterDelay(tick, replenish);
        test.runAfterDelay(90, () -> {
            long debit = supplied[0] - purifier.gasTank.getStored();
            System.out.println("Questweft partial Pu/Po/waste/O2/native debit " + owner.getProgress(pu) + "/"
                    + owner.getProgress(po) + "/" + owner.getProgress(waste) + "/" + owner.getProgress(oxygen) + "/" + debit);
            test.assertTrue(debit > 0 && owner.getProgress(oxygen) == debit && owner.getProgress(clumps) == 0,
                    "Intermediate gas consumption attribution");
            test.assertTrue(centrifuge.outputTank.getStored() == 10 && owner.getProgress(pu) == 10
                    && owner.getProgress(used) == 0 && owner.getProgress(spent) == 0, "Partial PRC or missing centrifuge");
            var produced = centrifuge.outputTank.extract(10, mekanism.api.Action.EXECUTE, mekanism.api.AutomationType.INTERNAL);
            test.assertTrue(prc.inputGasTank.insert(produced, mekanism.api.Action.EXECUTE,
                    mekanism.api.AutomationType.INTERNAL).isEmpty(), "PRC transfer");
        });
        test.runAfterDelay(310, () -> {
            long debit = supplied[0] - purifier.gasTank.getStored();
            System.out.println("Questweft Pu/Po/waste/used/spent/infusion/O2/clumps/alloy "
                    + java.util.List.of(pu, po, waste, used, spent, infusion, oxygen, clumps, alloy).stream()
                    .map(owner::getProgress).toList() + " native O2 debit=" + debit);
            test.assertTrue(owner.getProgress(oxygen) == debit && owner.getProgress(clumps) == 3
                    && owner.getProgress(alloy) == 1 && owner.getProgress(infusion) == 10, "Assisted item completion");
            test.assertTrue(activator.outputTank.getStored() == 10 && owner.getProgress(po) == 10
                    && owner.getProgress(waste) == 200 && owner.getProgress(pu) == 10, "Nuclear waste accounting");
            test.assertTrue(owner.getProgress(used) == 1000 && owner.getProgress(spent) == 1000
                    && prc.inputGasTank.isEmpty() && prc.outputGasTank.getStored() == 1000
                    && prc.getInventorySlots(null).stream().anyMatch(slot -> slot.getStack().is(MekanismItems.PLUTONIUM_PELLET.asItem())),
                    "PRC completion");
            for (var task : java.util.List.of(pu, po, waste, used, spent, infusion, oxygen, clumps, alloy)) {
                test.assertTrue(rival.getProgress(task) == 0, "Rival chemical credit");
                task.deleteSelf();
            }
        });
    }
}
