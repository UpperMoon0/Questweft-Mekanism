package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.api.Metrics;
import mekanism.api.Action;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.registries.MekanismBlocks;
import mekanism.common.registries.MekanismGases;
import mekanism.generators.common.registries.GeneratorsBlocks;
import mekanism.generators.common.registries.GeneratorsGases;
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
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(QuestweftMekanism.ID)
@PrefixGameTestTemplate(false)
public final class GeneratorGameTest {
    private static Object identity(String metric, BlockEntity target) {
        return Metrics.identity(new ResourceLocation(QuestweftMekanism.ID, metric), target);
    }

    @GameTest(template = "plant", timeoutTicks = 340)
    public static void fusionIgnition(GameTestHelper test) {
        BlockPos controller = new BlockPos(2, 4, 2);
        for (BlockPos cursor : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(4, 4, 4))) {
            int x = Math.abs(cursor.getX() - 2), y = Math.abs(cursor.getY() - 2), z = Math.abs(cursor.getZ() - 2);
            if (Math.max(x, Math.max(y, z)) == 2 && x + y + z != 6) {
                test.setBlock(cursor.immutable(), cursor.equals(controller) ? GeneratorsBlocks.FUSION_REACTOR_CONTROLLER.getBlock().defaultBlockState()
                        : GeneratorsBlocks.FUSION_REACTOR_FRAME.getBlock().defaultBlockState());
            }
        }
        TileEntityFusionReactorController tile = (TileEntityFusionReactorController) test.getBlockEntity(controller);
        test.runAfterDelay(50, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(data.isFormed() && !data.isBurning(), "Fusion frame did not form cold");
            test.assertTrue(identity("fusion_burning", tile) == data, "No fusion identity");
            for (String id : new String[]{"fusion_deuterium", "fusion_tritium", "fusion_water", "fusion_steam", "fusion_injection"})
                test.assertTrue(identity(id, tile) == data, "Missing fusion reading " + id);
            ItemStack fuel = new ItemStack(GeneratorsItems.HOHLRAUM.asItem());
            var tank = fuel.getCapability(Capabilities.GAS_HANDLER).orElse(null);
            test.assertTrue(tank != null, "No hohlraum capability");
            long capacity = tank.getTankCapacity(0);
            for (int i = 0; i < capacity && tank.getChemicalInTank(0).getAmount() < capacity; i++)
                tank.insertChemical(new mekanism.api.chemical.gas.GasStack(GeneratorsGases.FUSION_FUEL, capacity), Action.EXECUTE);
            test.assertTrue(tank.getChemicalInTank(0).getAmount() == capacity, "Hohlraum did not fill");
            data.setInjectionRate(4);
            data.deuteriumTank.setStack(new mekanism.api.chemical.gas.GasStack(GeneratorsGases.DEUTERIUM, 64));
            data.tritiumTank.setStack(new mekanism.api.chemical.gas.GasStack(GeneratorsGases.TRITIUM, 64));
            data.waterTank.setStack(new net.minecraftforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 5000));
            data.getInventorySlots(null).get(0).setStack(fuel);
            data.addTemperatureFromEnergyInput(mekanism.api.math.FloatingLong.create(2_000_000_000L));
        });
        test.runAfterDelay(51, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(data.isBurning() && data.getInventorySlots(null).get(0).isEmpty(), "Ignition did not consume hohlraum");
        });
        test.runAfterDelay(72, () -> {
            var data = tile.getMultiblock();
            System.out.println("Questweft fusion D/T=" + data.deuteriumTank.getStored() + "/" + data.tritiumTank.getStored()
                    + " burning=" + data.isBurning() + " water/steam=" + data.waterTank.getFluidAmount() + "/" + data.steamTank.getStored());
            test.assertTrue(data.isBurning() && data.getInjectionRate() == 4 && data.deuteriumTank.getStored() < 64
                    && data.deuteriumTank.getStored() == data.tritiumTank.getStored(), "Missing balanced fuel injection");
            test.assertTrue(data.waterTank.getFluidAmount() + data.steamTank.getStored() == 5000, "Unbalanced fusion coolant");
        });
        test.runAfterDelay(140, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(!data.isBurning() && data.fuelTank.isEmpty(), "Fusion still burning without fuel");
            test.setBlock(new BlockPos(2, 0, 2), Blocks.AIR);
        });
        test.runAfterDelay(195, () -> {
            test.assertTrue(identity("fusion_burning", tile) == null, "Invalid fusion frame retained credit");
            test.setBlock(new BlockPos(2, 0, 2), GeneratorsBlocks.FUSION_REACTOR_FRAME.getBlock().defaultBlockState());
        });
        test.runAfterDelay(250, () -> {
            test.assertTrue(identity("fusion_burning", tile) == tile.getMultiblock() && !tile.getMultiblock().isBurning(),
                    "Fusion did not reform idle");
            System.out.println("Questweft fusion ignition, depletion and reformation passed");
            test.succeed();
        });
    }

    @GameTest(template = "plant", timeoutTicks = 340)
    public static void fissionBurn(GameTestHelper test) {
        for (BlockPos cursor : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(4, 4, 4))) {
            BlockPos p = cursor.immutable();
            if (p.getX() % 4 == 0 || p.getZ() % 4 == 0 || p.getY() % 4 == 0)
                test.setBlock(p, GeneratorsBlocks.FISSION_REACTOR_CASING.getBlock().defaultBlockState());
        }
        test.setBlock(new BlockPos(2, 1, 2), GeneratorsBlocks.FISSION_FUEL_ASSEMBLY.getBlock().defaultBlockState());
        test.setBlock(new BlockPos(2, 2, 2), GeneratorsBlocks.FISSION_FUEL_ASSEMBLY.getBlock().defaultBlockState());
        test.setBlock(new BlockPos(2, 3, 2), GeneratorsBlocks.CONTROL_ROD_ASSEMBLY.getBlock().defaultBlockState());
        TileEntityFissionReactorCasing tile = (TileEntityFissionReactorCasing) test.getBlockEntity(BlockPos.ZERO);
        test.runAfterDelay(50, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(data.isFormed() && !data.isBurning(), "Fission did not form");
            test.assertTrue(identity("fission_waste", tile) == data, "Fission identity missing");
            data.fluidCoolantTank.setStack(new net.minecraftforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 200000));
            data.fuelTank.setStack(new mekanism.api.chemical.gas.GasStack(MekanismGases.FISSILE_FUEL, 100));
            data.setRateLimit(1);
            data.setActive(true);
        });
        test.runAfterDelay(53, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(data.isBurning() && data.lastBurnRate == 1 && data.wasteTank.getStored() > 0, "Fission burn and waste");
        });
        test.runAfterDelay(100, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(data.isBurning() && data.fuelTank.getStored() + data.wasteTank.getStored() == 100
                    && data.wasteTank.getStored() >= 48 && data.getDamagePercent() == 0, "Sustained burn balance");
            test.assertTrue(MetricChecks.read("fission_boil_efficiency", tile) == 10000
                    && MetricChecks.read("fission_forced_shutdown", tile) == 0, "Fission efficiency or forced shutdown");
            data.setActive(false);
        });
        test.runAfterDelay(112, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(!data.isBurning() && data.fuelTank.getStored() >= 48 && data.getDamagePercent() == 0,
                    "Control rods failed to stop burn");
            data.setActive(true);
        });
        test.runAfterDelay(185, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(!data.isBurning() && data.fuelTank.isEmpty() && data.wasteTank.getStored() == 100, "Fission depletion or waste");
            for (String id : new String[]{"fission_water", "fission_gas_coolant", "fission_heated", "fission_temperature"})
                test.assertTrue(identity(id, tile) == data, "Missing fission reading " + id);
            test.assertTrue(data.fluidCoolantTank.getFluidAmount() + data.heatedCoolantTank.getStored() == 200000 && data.heatedCoolantTank.getStored() > 0,
                    "Water and steam imbalance");
            System.out.println("Questweft fission cooling water=" + data.fluidCoolantTank.getFluidAmount()
                    + " steam=" + data.heatedCoolantTank.getStored() + " waste=" + data.wasteTank.getStored());
            data.setActive(false);
            test.setBlock(new BlockPos(2, 3, 2), Blocks.AIR);
        });
        test.runAfterDelay(235, () -> {
            test.assertTrue(identity("fission_waste", tile) == null, "Invalid fission frame retained credit");
            test.setBlock(new BlockPos(2, 3, 2), GeneratorsBlocks.CONTROL_ROD_ASSEMBLY.getBlock().defaultBlockState());
            test.setBlock(new BlockPos(1, 0, 0), Blocks.AIR);
        });
        test.runAfterDelay(243, () -> {
            test.setBlock(new BlockPos(1, 0, 0), GeneratorsBlocks.FISSION_REACTOR_CASING.getBlock().defaultBlockState());
        });
        test.runAfterDelay(295, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(data.isFormed() && !data.isBurning() && data.wasteTank.getStored() == 100
                    && identity("fission_waste", tile) == data, "Fission repair formed=" + data.isFormed() + " waste=" + data.wasteTank.getStored());
            System.out.println("Questweft fission sustained burn, stop, depletion and repair efficiency=" + data.getBoilEfficiency());
            test.succeed();
        });
    }

    @GameTest(template = "tower", timeoutTicks = 340)
    public static void turbinePower(GameTestHelper test) {
        SolarChecks.start(test);
        for (BlockPos cursor : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(4, 6, 4))) {
            BlockPos p = cursor.immutable();
            boolean center = p.getX() == 2 && p.getZ() == 2;
            if (p.getX() % 4 == 0 || p.getZ() % 4 == 0 || p.getY() % 6 == 0) {
                test.setBlock(p, center && p.getY() == 6 ? GeneratorsBlocks.TURBINE_VENT.getBlock().defaultBlockState() :
                        GeneratorsBlocks.TURBINE_CASING.getBlock().defaultBlockState());
            } else if (p.getY() == 4) {
                test.setBlock(p, center ? GeneratorsBlocks.ROTATIONAL_COMPLEX.getBlock().defaultBlockState() : MekanismBlocks.PRESSURE_DISPERSER.getBlock().defaultBlockState());
            } else if (p.getY() == 5) {
                test.setBlock(p, center ? GeneratorsBlocks.ELECTROMAGNETIC_COIL.getBlock().defaultBlockState() : GeneratorsBlocks.SATURATING_CONDENSER.getBlock().defaultBlockState());
            } else if (center) {
                test.setBlock(p, GeneratorsBlocks.TURBINE_ROTOR.getBlock().defaultBlockState());
                TileEntityTurbineRotor rotor = (TileEntityTurbineRotor) test.getBlockEntity(p);
                test.assertTrue(rotor.addBlade(false) && rotor.addBlade(false), "Failed to install turbine blades");
            }
        }
        TileEntityTurbineCasing tile = (TileEntityTurbineCasing) test.getBlockEntity(BlockPos.ZERO);
        test.runAfterDelay(50, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(data.isFormed() && data.blades == 6 && data.vents == 1, "Turbine did not form");
            test.assertTrue(identity("turbine_flow", tile) == data, "Turbine identity missing");
            test.assertTrue(data.energyContainer.isEmpty(), "Unpowered turbine credited");
            for (String id : new String[]{"turbine_power", "turbine_condensate", "turbine_steam"})
                test.assertTrue(identity(id, tile) == data, "Missing turbine reading " + id);
            test.assertTrue(data.getProductionRate().isZero(), "Unpowered rate");
            data.gasTank.setStack(new mekanism.api.chemical.gas.GasStack(MekanismGases.STEAM, 10000));
        });
        test.runAfterDelay(51, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(data.getProductionRate().longValue() > 0 && data.clientFlow > 0, "Idle turbine");
            MetricChecks.energy(test, "turbine_power", tile, data.getProductionRate().longValue());
            System.out.println("Questweft turbine " + data.clientFlow + " mB/t generated "
                    + data.getProductionRate().longValue() + " J/t");
        });
        test.runAfterDelay(65, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(data.gasTank.getStored() < 10000 && !data.energyContainer.isEmpty(), "Steam consumption or generated power missing");
            test.setBlock(new BlockPos(2, 4, 2), Blocks.AIR);
        });
        test.runAfterDelay(125, () -> {
            test.assertTrue(identity("turbine_flow", tile) == null, "Missing complex retained turbine flow");
            test.setBlock(new BlockPos(2, 4, 2), GeneratorsBlocks.ROTATIONAL_COMPLEX.getBlock().defaultBlockState());
            test.setBlock(new BlockPos(1, 0, 0), Blocks.AIR);
        });
        test.runAfterDelay(133, () -> {
            test.setBlock(new BlockPos(1, 0, 0), GeneratorsBlocks.TURBINE_CASING.getBlock().defaultBlockState());
        });
        test.runAfterDelay(185, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(data.isFormed() && data.blades == 6 && identity("turbine_power", tile) == data,
                    "Turbine repair formed=" + data.isFormed() + " blades=" + data.blades);
            System.out.println("Questweft turbine steam, power and repair passed");
            test.succeed();
        });
    }
}
