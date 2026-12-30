package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.api.Metrics;
import mekanism.api.Action;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.registries.MekanismBlocks;
import mekanism.common.registries.MekanismChemicals;
import mekanism.generators.common.registries.GeneratorsBlocks;
import mekanism.generators.common.registries.GeneratorsChemicals;
import mekanism.generators.common.registries.GeneratorsItems;
import mekanism.generators.common.tile.fission.TileEntityFissionReactorCasing;
import mekanism.generators.common.tile.fusion.TileEntityFusionReactorController;
import mekanism.generators.common.tile.turbine.TileEntityTurbineCasing;
import mekanism.generators.common.tile.turbine.TileEntityTurbineRotor;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(QuestweftMekanism.ID)
@PrefixGameTestTemplate(false)
public final class GeneratorGameTest {
    private static Object identity(String metric, BlockEntity target) {
        return Metrics.identity(ResourceLocation.fromNamespaceAndPath(QuestweftMekanism.ID, metric), target);
    }

    private static void sample(GameTestHelper test, BlockEntity tile, String metric, long base, long expected) {
        var file = dev.ftb.mods.ftbquests.quest.ServerQuestFile.INSTANCE;
        var owner = file.getOrCreateTeamData(java.util.UUID.randomUUID());
        var rival = file.getOrCreateTeamData(java.util.UUID.randomUUID());
        var quest = new dev.ftb.mods.ftbquests.quest.Quest(base,
                new dev.ftb.mods.ftbquests.quest.Chapter(base + 1, file, new dev.ftb.mods.ftbquests.quest.ChapterGroup(base + 2, file)));
        var id = ResourceLocation.fromNamespaceAndPath(QuestweftMekanism.ID, metric);
        var task = (dev.nstut.questweft.MeasurementTask) dev.ftb.mods.ftbquests.quest.task.TaskTypes.TYPES.get(id)
                .createTask(base + 3, quest);
        var tag = new net.minecraft.nbt.CompoundTag();
        tag.putString("scope", "LINKED");
        tag.putLong("threshold", expected);
        task.readData(tag, test.getLevel().registryAccess());
        task.onCreated();
        MekanismGameTest.link(test, owner.getTeamId(), tile);
        try {
            var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(test.getLevel());
            task.submitTask(owner, player, ItemStack.EMPTY);
            task.submitTask(rival, player, ItemStack.EMPTY);
            test.assertTrue(owner.getProgress(task) == expected && rival.getProgress(task) == 0,
                    metric + " team=" + owner.getProgress(task) + " expected=" + expected);
        } finally {
            task.deleteSelf();
            MekanismGameTest.link(test, owner.getTeamId(), null);
        }
    }

    @GameTest(template = "plant", timeoutTicks = 270)
    public static void fusionIgnition(GameTestHelper test) {
        BlockPos controller = new BlockPos(2, 4, 2);
        for (BlockPos cursor : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(4, 4, 4))) {
            int x = Math.abs(cursor.getX() - 2), y = Math.abs(cursor.getY() - 2), z = Math.abs(cursor.getZ() - 2);
            if (Math.max(x, Math.max(y, z)) == 2 && x + y + z != 6) {
                test.setBlock(cursor.immutable(), cursor.equals(controller) ? GeneratorsBlocks.FUSION_REACTOR_CONTROLLER.defaultState()
                        : GeneratorsBlocks.FUSION_REACTOR_FRAME.defaultState());
            }
        }
        TileEntityFusionReactorController tile = test.getBlockEntity(controller);
        test.runAfterDelay(50, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(data.isFormed() && !data.isBurning(), "Fusion frame did not form cold");
            test.assertTrue(identity("fusion_burning", tile) == data, "No fusion identity");
            ItemStack fuel = new ItemStack(GeneratorsItems.HOHLRAUM.get());
            var tank = Capabilities.CHEMICAL.getCapability(fuel);
            test.assertTrue(tank != null, "No hohlraum capability");
            long capacity = tank.getChemicalTankCapacity(0);
            for (int i = 0; i < capacity && tank.getChemicalInTank(0).getAmount() < capacity; i++)
                tank.insertChemical(GeneratorsChemicals.FUSION_FUEL.asStack(capacity), Action.EXECUTE);
            test.assertTrue(tank.getChemicalInTank(0).getAmount() == capacity, "Hohlraum did not fill");
            data.getInventorySlots(null).getFirst().setStack(fuel);
            data.addTemperatureFromEnergyInput(2_000_000_000L);
        });
        test.runAfterDelay(51, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(data.isBurning() && data.getInventorySlots(null).getFirst().isEmpty(), "Ignition did not consume hohlraum");
        });
        test.runAfterDelay(70, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(!data.isBurning() && data.fuelTank.isEmpty(), "Fusion still burning without fuel");
            test.setBlock(new BlockPos(2, 0, 2), Blocks.AIR);
        });
        test.runAfterDelay(125, () -> {
            test.assertTrue(identity("fusion_burning", tile) == null, "Invalid fusion frame retained credit");
            test.setBlock(new BlockPos(2, 0, 2), GeneratorsBlocks.FUSION_REACTOR_FRAME.defaultState());
        });
        test.runAfterDelay(210, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(data.isFormed() && !data.isBurning() && identity("fusion_formed", tile) == data, "Fusion repair failed");
            sample(test, tile, "fusion_formed", 728100, 1);
            System.out.println("FUSION ignited=1 depleted=1 broken=1 repaired=1 team=1 rival=0");
            test.succeed();
        });
    }

    @GameTest(template = "plant", timeoutTicks = 270)
    public static void fissionBurn(GameTestHelper test) {
        for (BlockPos cursor : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(4, 4, 4))) {
            BlockPos p = cursor.immutable();
            if (p.getX() % 4 == 0 || p.getZ() % 4 == 0 || p.getY() % 4 == 0)
                test.setBlock(p, GeneratorsBlocks.FISSION_REACTOR_CASING.defaultState());
        }
        test.setBlock(new BlockPos(2, 1, 2), GeneratorsBlocks.FISSION_FUEL_ASSEMBLY.defaultState());
        test.setBlock(new BlockPos(2, 2, 2), GeneratorsBlocks.FISSION_FUEL_ASSEMBLY.defaultState());
        test.setBlock(new BlockPos(2, 3, 2), GeneratorsBlocks.CONTROL_ROD_ASSEMBLY.defaultState());
        TileEntityFissionReactorCasing tile = test.getBlockEntity(BlockPos.ZERO);
        test.runAfterDelay(50, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(data.isFormed() && !data.isBurning(), "Fission did not form");
            test.assertTrue(identity("fission_waste", tile) == data, "Fission identity missing");
            data.coolantTank.getFluidTank().setStack(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 10000));
            data.fuelTank.setStack(MekanismChemicals.FISSILE_FUEL.asStack(5));
            data.setRateLimit(1);
            data.setActive(true);
        });
        long[] held = {0};
        test.runAfterDelay(53, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(data.isBurning() && data.lastBurnRate == 1 && data.wasteTank.getStored() > 0, "Fission burn and waste");
            data.setActive(false);
            held[0] = data.fuelTank.getStored();
        });
        test.runAfterDelay(65, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(!data.isBurning() && held[0] > 0 && data.fuelTank.getStored() == held[0], "Inactive reactor consumed fuel");
            data.setActive(true);
        });
        test.runAfterDelay(75, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(!data.isBurning() && data.fuelTank.isEmpty() && data.wasteTank.getStored() == 5, "Fission depletion or waste");
            sample(test, tile, "fission_waste", 728200, 5);
            data.setActive(false);
            test.setBlock(new BlockPos(2, 3, 2), Blocks.AIR);
        });
        test.runAfterDelay(125, () -> {
            test.assertTrue(identity("fission_waste", tile) == null, "Invalid fission frame retained credit");
            test.setBlock(new BlockPos(2, 3, 2), GeneratorsBlocks.CONTROL_ROD_ASSEMBLY.defaultState());
        });
        // Request a native frame check, as on a casing interaction after an interior repair.
        test.runAfterDelay(155, () -> {
            if (!tile.getMultiblock().isFormed()) tile.getStructure().runUpdate(tile);
        });
        test.runAfterDelay(210, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(data.isFormed() && !data.isBurning() && identity("fission_formed", tile) == data, "Fission repair failed");
            sample(test, tile, "fission_formed", 728210, 1);
            System.out.println("FISSION fuel=5 pausedRemaining=" + held[0] + " waste=5 team=5 rival=0 broken=1 repaired=1");
            test.succeed();
        });
    }

    @GameTest(template = "tower", timeoutTicks = 270)
    public static void turbinePower(GameTestHelper test) {
        for (BlockPos cursor : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(4, 6, 4))) {
            BlockPos p = cursor.immutable();
            boolean center = p.getX() == 2 && p.getZ() == 2;
            if (p.getX() % 4 == 0 || p.getZ() % 4 == 0 || p.getY() % 6 == 0) {
                test.setBlock(p, center && p.getY() == 6 ? GeneratorsBlocks.TURBINE_VENT.defaultState() :
                        GeneratorsBlocks.TURBINE_CASING.defaultState());
            } else if (p.getY() == 4) {
                test.setBlock(p, center ? GeneratorsBlocks.ROTATIONAL_COMPLEX.defaultState() : MekanismBlocks.PRESSURE_DISPERSER.defaultState());
            } else if (p.getY() == 5) {
                test.setBlock(p, center ? GeneratorsBlocks.ELECTROMAGNETIC_COIL.defaultState() : GeneratorsBlocks.SATURATING_CONDENSER.defaultState());
            } else if (center) {
                test.setBlock(p, GeneratorsBlocks.TURBINE_ROTOR.defaultState());
                TileEntityTurbineRotor rotor = test.getBlockEntity(p);
                test.assertTrue(rotor.addBlade(false) && rotor.addBlade(false), "Failed to install turbine blades");
            }
        }
        TileEntityTurbineCasing tile = test.getBlockEntity(BlockPos.ZERO);
        test.runAfterDelay(50, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(data.isFormed() && data.blades == 6 && data.vents == 1, "Turbine did not form");
            test.assertTrue(identity("turbine_flow", tile) == data, "Turbine identity missing");
            test.assertTrue(data.energyContainer.isEmpty(), "Unpowered turbine credited");
            data.chemicalTank.setStack(MekanismChemicals.STEAM.asStack(10000));
        });
        test.runAfterDelay(65, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(data.chemicalTank.getStored() < 10000 && !data.energyContainer.isEmpty(), "Steam consumption or generated power missing");
            System.out.println("TURBINE steamUsed=" + (10000 - data.chemicalTank.getStored()) + " joules=" + data.energyContainer.getEnergy());
            sample(test, tile, "turbine_blades", 728300, 6);
            test.setBlock(new BlockPos(2, 4, 2), Blocks.AIR);
        });
        test.runAfterDelay(125, () -> {
            test.assertTrue(identity("turbine_flow", tile) == null, "Missing complex retained turbine flow");
            test.setBlock(new BlockPos(2, 4, 2), GeneratorsBlocks.ROTATIONAL_COMPLEX.defaultState());
        });
        test.runAfterDelay(155, () -> {
            if (!tile.getMultiblock().isFormed()) tile.getStructure().runUpdate(tile);
        });
        test.runAfterDelay(210, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(data.isFormed() && data.blades == 6 && identity("turbine_flow", tile) == data, "Turbine repair failed");
            sample(test, tile, "turbine_formed", 728310, 1);
            System.out.println("TURBINE blades=6 team=6 rival=0 broken=1 repaired=1");
            test.succeed();
        });
    }
}
