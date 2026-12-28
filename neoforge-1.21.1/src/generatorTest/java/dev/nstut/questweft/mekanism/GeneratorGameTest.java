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

    @GameTest(template = "plant", timeoutTicks = 190)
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
            System.out.println("Questweft fusion ignition and depletion passed");
            test.succeed();
        });
    }

    @GameTest(template = "plant", timeoutTicks = 190)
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
        test.runAfterDelay(53, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(data.isBurning() && data.lastBurnRate == 1 && data.wasteTank.getStored() > 0, "Fission burn and waste");
        });
        test.runAfterDelay(75, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(!data.isBurning() && data.fuelTank.isEmpty() && data.wasteTank.getStored() == 5, "Fission depletion or waste");
            data.setActive(false);
            test.setBlock(new BlockPos(2, 3, 2), Blocks.AIR);
        });
        test.runAfterDelay(125, () -> {
            test.assertTrue(identity("fission_waste", tile) == null, "Invalid fission frame retained credit");
            System.out.println("Questweft fission fuel and waste balance passed");
            test.succeed();
        });
    }

    @GameTest(template = "tower", timeoutTicks = 190)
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
            test.setBlock(new BlockPos(2, 4, 2), Blocks.AIR);
        });
        test.runAfterDelay(125, () -> {
            test.assertTrue(identity("turbine_flow", tile) == null, "Missing complex retained turbine flow");
            System.out.println("Questweft turbine steam and power passed");
            test.succeed();
        });
    }
}
