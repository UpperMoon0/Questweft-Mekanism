package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.api.Metrics;
import mekanism.api.Action;
import mekanism.common.lib.frequency.Frequency.FrequencyIdentity;
import mekanism.common.lib.frequency.FrequencyType;
import mekanism.common.tile.qio.TileEntityQIODriveArray;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.UUID;
import mekanism.api.AutomationType;
import mekanism.api.math.FloatingLong;
import mekanism.common.registries.MekanismBlocks;
import mekanism.common.tile.multiblock.TileEntityInductionCasing;
import dev.nstut.questweft.api.EditorRules;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(QuestweftMekanism.ID)
@PrefixGameTestTemplate(false)
public final class StructureGameTest {
    private static Object identity(String metric, BlockEntity target) {
        return Metrics.identity(new ResourceLocation(QuestweftMekanism.ID, metric), target);
    }

    @GameTest(template = "reactor", timeoutTicks = 1030)
    public static void spsTransactions(GameTestHelper test) {
        var rule = EditorRules.forMetric(ResourceLocation.parse("questweft_mekanism:machine_active"));
        test.assertTrue(rule.problem("mekanism:crusher").isEmpty(), "Valid machine target rejected");
        test.assertTrue(rule.problem("minecraft:stone").equals("questweft.editor.machine"), "Invalid machine target accepted");
        test.assertTrue(rule.problem("mekanism:crusher@up").equals("questweft.editor.unsided"), "Side accepted");
        BlockPos feed = new BlockPos(0, 3, 3);
        var shell = new java.util.ArrayList<mekanism.common.tile.multiblock.TileEntitySPSCasing>();
        for (BlockPos cursor : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(6, 6, 6))) {
            int x = Math.abs(cursor.getX() - 3), y = Math.abs(cursor.getY() - 3), z = Math.abs(cursor.getZ() - 3);
            if (Math.max(x, Math.max(y, z)) != 3 || x + y + z > 7) continue;
            var pos = cursor.immutable();
            test.setBlock(pos, pos.equals(feed) ? MekanismBlocks.SPS_PORT.getBlock().defaultBlockState() : MekanismBlocks.SPS_CASING.getBlock().defaultBlockState());
            shell.add((mekanism.common.tile.multiblock.TileEntitySPSCasing) test.getBlockEntity(pos));
        }
        test.setBlock(feed.east(), MekanismBlocks.SUPERCHARGED_COIL.getBlock().defaultBlockState());
        mekanism.common.tile.multiblock.TileEntitySPSPort port = (mekanism.common.tile.multiblock.TileEntitySPSPort) test.getBlockEntity(feed);
        var energy = port.getEnergyContainers(null).get(0);
        int amount = mekanism.common.config.MekanismConfig.general.spsInputPerAntimatter.get();
        var checks = new SpsChecks();
        test.runAfterDelay(50, () -> {
            var data = port.getMultiblock();
            test.assertTrue(data.isFormed(), "Block-built SPS failed formation");
            var masters = shell.stream().filter(c -> c.isMaster()).toList();
            test.assertTrue(masters.size() == 1, "SPS must elect one source");
            var spsSource = masters.get(0);
            checks.prepare(test, spsSource);
            test.assertTrue(identity("sps_antimatter", port) == data && identity("sps_formed", spsSource) == data,
                    "SPS endpoints disagree");
            data.inputTank.setStack(new mekanism.api.chemical.gas.GasStack(mekanism.common.registries.MekanismGases.POLONIUM, amount));
        });
        test.runAfterDelay(75, () -> {
            var data = port.getMultiblock();
            var rates = ((SpsWindow.Source)data).questweft$window();
            test.assertTrue(rates.read(test.getLevel().getGameTime(), true) == 0,
                    "Unpowered stock counted as production");
            test.assertTrue(QuestweftMekanism.chemicalStock(port, "gas/mekanism:polonium") == amount
                    && QuestweftMekanism.chemicalStock(port, "mekanism:polonium") == amount
                    && QuestweftMekanism.chemicalStock(port, "pigment/mekanism:polonium") == -1,
                    "SPS chemical registry filter mismatch");
            var options = EditorRules.choicesFor(ResourceLocation.parse("questweft_mekanism:chemical_stock"));
            test.assertTrue(options.contains("mekanism:polonium") && !options.contains("mekanism:empty"),
                    "Invalid registered chemicals");
            System.out.println("Questweft chemical filters " + options.size() + " including " + amount + " mB polonium");
            checks.check(test, 0, false);
            energy.setEnergy(energy.getMaxEnergy());
        });
        test.runAfterDelay(80, () -> {
            var data = port.getMultiblock();
            var rates = ((SpsWindow.Source)data).questweft$window();
            test.assertTrue(data.outputTank.getStored() == 1 && data.inputTank.isEmpty(), "Coil failed conversion");
            data.outputTank.setEmpty();
            long now = test.getLevel().getGameTime();
            test.assertTrue(rates.read(now, false) == amount && rates.read(now, true) == 1, "SPS output removal erased history");
        });
        test.runAfterDelay(110, () -> {
            var rates = ((SpsWindow.Source)port.getMultiblock()).questweft$window();
            test.assertTrue(rates.read(test.getLevel().getGameTime(), true) == 0,
                    "Idle SPS replayed a transaction");
            checks.check(test, amount, false);
            test.setBlock(new BlockPos(6, 6, 3), Blocks.AIR);
        });
        test.runAfterDelay(150, () -> {
            test.assertTrue(!port.getMultiblock().isFormed() && identity("sps_antimatter", port) == null,
                    "Broken SPS still counted");
            System.out.println("Questweft block-built SPS reaction and removal passed");
            test.setBlock(new BlockPos(6, 6, 3), MekanismBlocks.SPS_CASING.getBlock().defaultBlockState());
        });
        test.runAfterDelay(215, () -> {
            var data = port.getMultiblock();
            test.assertTrue(data.isFormed() && identity("sps_formed", port) == data && data.outputTank.isEmpty()
                    && ((SpsWindow.Source)data).questweft$window().read(test.getLevel().getGameTime(), true) == 0,
                    "SPS repair gave stale credit");
            System.out.println("Questweft SPS repaired, idle window cleared");
            checks.check(test, amount, true);
            TransferChecks.chemicals(test);
        });
    }

    @GameTest(template = "plant", timeoutTicks = 340)
    public static void boilerSteam(GameTestHelper test) {
        for (BlockPos cursor : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(4, 4, 4))) {
            BlockPos p = cursor.immutable();
            if (p.getX() % 4 == 0 || p.getZ() % 4 == 0 || p.getY() % 4 == 0) {
                test.setBlock(p, MekanismBlocks.BOILER_CASING.getBlock().defaultBlockState());
            } else if (p.getY() == 2) test.setBlock(p, MekanismBlocks.PRESSURE_DISPERSER.getBlock().defaultBlockState());
        }
        test.setBlock(new BlockPos(2, 1, 2), MekanismBlocks.SUPERHEATING_ELEMENT.getBlock().defaultBlockState());
        mekanism.common.tile.multiblock.TileEntityBoilerCasing casing = (mekanism.common.tile.multiblock.TileEntityBoilerCasing) test.getBlockEntity(BlockPos.ZERO);
        test.runAfterDelay(50, () -> {
            var data = casing.getMultiblock();
            test.assertTrue(data.isFormed() && data.superheatingElements == 1, "Boiler formation failed");
            test.assertTrue(identity("boiler_steam", casing) == data, "Missing boiler identity");
            data.waterTank.setStack(new net.minecraftforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000));
        });
        test.runAfterDelay(60, () -> {
            var data = casing.getMultiblock();
            test.assertTrue(data.steamTank.isEmpty(), "Cold boiler generated steam");
            data.heatCapacitor.setHeat(1500 * data.heatCapacitor.getHeatCapacity());
        });
        test.runAfterDelay(85, () -> {
            var data = casing.getMultiblock();
            test.assertTrue(data.steamTank.getStored() > 0 && data.waterTank.getFluidAmount() < 1000, "Boiler failed to produce steam");
            test.setBlock(new BlockPos(2, 2, 2), Blocks.AIR);
        });
        test.runAfterDelay(130, () -> {
            test.assertTrue(identity("boiler_steam", casing) == null, "Invalid boiler retained steam measurement");
            System.out.println("Questweft boiler steam and invalidation passed");
            test.setBlock(new BlockPos(2, 2, 2), MekanismBlocks.PRESSURE_DISPERSER.getBlock().defaultBlockState());
        });
        test.runAfterDelay(135, () -> test.setBlock(new BlockPos(1, 0, 0), Blocks.AIR));
        test.runAfterDelay(145, () -> test.setBlock(new BlockPos(1, 0, 0), MekanismBlocks.BOILER_CASING.getBlock().defaultBlockState()));
        test.runAfterDelay(195, () -> {
            var data = casing.getMultiblock();
            test.assertTrue(data.isFormed() && identity("boiler_steam", casing) == data
                    && data.waterTank.getFluidAmount() + data.steamTank.getStored() == 1000, "Boiler repair formed=" + data.isFormed() + " steam=" + data.steamTank.getStored());
            System.out.println("Questweft boiler repaired steam=" + data.steamTank.getStored());
            networkTopology(test);
        });
    }

    @GameTest(template = "plant", timeoutTicks = 340)
    public static void evaporation(GameTestHelper test) {
        BlockPos controller = new BlockPos(1, 1, 0);
        for (BlockPos cursor : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(3, 4, 3))) {
            BlockPos p = cursor.immutable();
            if (p.getX() % 3 == 0 || p.getZ() % 3 == 0 || p.getY() == 0)
                test.setBlock(p, p.equals(controller) ? MekanismBlocks.THERMAL_EVAPORATION_CONTROLLER.getBlock().defaultBlockState()
                        : MekanismBlocks.THERMAL_EVAPORATION_BLOCK.getBlock().defaultBlockState());
        }
        mekanism.common.tile.multiblock.TileEntityThermalEvaporationController tile = (mekanism.common.tile.multiblock.TileEntityThermalEvaporationController) test.getBlockEntity(controller);
        test.runAfterDelay(50, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(data.isFormed() && data.height() == 5, "Evaporation tower did not form");
            test.assertTrue(identity("evaporation_output", tile) == data, "Missing evaporation identity");
            data.inputTank.setStack(new net.minecraftforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 10000));
            data.heatCapacitor.setHeat(2000 * data.heatCapacitor.getHeatCapacity());
        });
        test.runAfterDelay(110, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(data.outputTank.getFluidAmount() > 0 && data.inputTank.getFluidAmount() < 10000, "No evaporation");
            test.setBlock(BlockPos.ZERO, Blocks.AIR);
        });
        test.runAfterDelay(160, () -> {
            test.assertTrue(identity("evaporation_output", tile) == null, "Stale brine after dismantling");
            System.out.println("Questweft evaporation and invalidation passed");
            test.setBlock(BlockPos.ZERO, MekanismBlocks.THERMAL_EVAPORATION_BLOCK.getBlock().defaultBlockState());
        });
        test.runAfterDelay(220, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(data.isFormed() && data.outputTank.getFluidAmount() > 0
                    && identity("evaporation_output", tile) == data, "Evaporation tank repair");
            System.out.println("Questweft evaporation repaired brine=" + data.outputTank.getFluidAmount());
            pipeThroughput(test);
        });
    }

    @GameTest(template = "matrix", timeoutTicks = 900)
    public static void inductionMatrixScope(GameTestHelper test) {
        BlockPos a = new BlockPos(0, 1, 1);
        BlockPos b = new BlockPos(3, 1, 1);
        BlockPos provider = new BlockPos(2, 1, 1);
        BlockPos cell = new BlockPos(1, 1, 1);
        BlockPos frame = new BlockPos(1, 2, 1);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(3, 2, 2))) {
            var block = pos.equals(cell) ? MekanismBlocks.BASIC_INDUCTION_CELL.getBlock().defaultBlockState()
                    : pos.equals(provider) ? MekanismBlocks.BASIC_INDUCTION_PROVIDER.getBlock().defaultBlockState()
                    : pos.equals(a) || pos.equals(b) ? MekanismBlocks.INDUCTION_PORT.getBlock().defaultBlockState()
                    : MekanismBlocks.INDUCTION_CASING.getBlock().defaultBlockState();
            test.setBlock(pos.immutable(), block);
        }
        TileEntityInductionCasing first = (TileEntityInductionCasing) test.getBlockEntity(a);
        TileEntityInductionCasing second = (TileEntityInductionCasing) test.getBlockEntity(b);
        test.runAfterDelay(40, () -> {
            var matrix = first.getMultiblock();
            test.assertTrue(matrix.isFormed() && matrix.getStorageCap().longValue() > 0, "Matrix did not form");
            test.assertTrue(matrix.getCellCount() == 1 && matrix.getProviderCount() == 1, "Incorrect installed hardware");
            test.assertTrue(matrix.getTransferCap().longValue() > 0 && matrix.getEnergy().longValue() == 0, "Incorrect provider limit or initial charge");
            for (String metric : new String[]{"matrix_cells", "matrix_providers", "matrix_transfer", "matrix_energy",
                    "matrix_capacity", "matrix_formed", "matrix_input", "matrix_output",
                    "matrix_capacity_fe", "energy_stored"}) {
                test.assertTrue(identity(metric, first) == matrix && identity(metric, second) == matrix,
                        "Duplicate matrix measurement for " + metric);
            }
            test.assertTrue(identity("energy_stored", test.getBlockEntity(cell)) == matrix, "Cell counted twice");
            test.assertTrue(QuestweftMekanism.energyStored(first, "mekanism:induction_casing") == -1,
                    "Energy filter ignored the bound port");
            var storage = matrix.getEnergyContainer();
            test.assertTrue(storage.insert(FloatingLong.create(8192), Action.SIMULATE, AutomationType.EXTERNAL).longValue() == 0 && matrix.getEnergy().longValue() == 0,
                    "Simulated matrix charge mutated storage");
            test.assertTrue(storage.insert(FloatingLong.create(8192), Action.EXECUTE, AutomationType.EXTERNAL).longValue() == 0, "Matrix rejected input");
        });
        test.runAfterDelay(43, () -> {
            var matrix = second.getMultiblock();
            MetricChecks.energy(test, "matrix_energy", second, 8192);
            test.assertTrue(matrix.getEnergy().longValue() == 8192, "Second port missed stored energy");
            test.assertTrue(matrix.getEnergyContainer().extract(FloatingLong.create(3072), Action.EXECUTE, AutomationType.EXTERNAL).longValue() == 3072,
                    "Matrix did not supply energy");
        });
        test.runAfterDelay(46, () -> {
            test.assertTrue(first.getMultiblock().getEnergy().longValue() == 5120, "Matrix energy imbalance");
            System.out.println("Questweft matrix charge and discharge passed");
            test.setBlock(frame, Blocks.AIR);
        });
        test.runAfterDelay(80, () -> {
            for (String metric : new String[]{"matrix_capacity", "matrix_cells", "matrix_providers", "matrix_transfer", "matrix_energy"}) {
                var broken = Metrics.inspect(() -> identity(metric, first));
                test.assertTrue(broken.value() == null && broken.reason() == Metrics.Failure.STRUCTURE,
                        "Dismantled matrix not diagnosed for " + metric);
            }
            test.assertTrue(QuestweftMekanism.energyStored(second, "") == -1, "Stale matrix energy");
            test.setBlock(frame, MekanismBlocks.INDUCTION_CASING.getBlock().defaultBlockState());
        });
        test.runAfterDelay(120, () -> {
            test.assertTrue(first.getMultiblock().isFormed() && first.getMultiblock().getEnergy().longValue() == 5120,
                    "Stored charge lost or duplicated on reformation");
            var repaired = Metrics.inspect(() -> identity("matrix_energy", first));
            test.assertTrue(repaired.reason() == Metrics.Failure.UNKNOWN, "Stale broken structure reason");
            test.assertTrue(repaired.value() == first.getMultiblock()
                    && identity("matrix_energy", second) == first.getMultiblock(), "Reformed ports report separate structures");
            qioFrequencyScope(test);
            TransferChecks.start(test);
            System.out.println("Questweft reformed matrix energy and identity passed");
        });
    }

    private static void qioFrequencyScope(GameTestHelper test) {
        BlockPos a = new BlockPos(0, 1, 1);
        BlockPos b = new BlockPos(2, 1, 1);
        test.setBlock(a, MekanismBlocks.QIO_DRIVE_ARRAY.getBlock().defaultBlockState());
        test.setBlock(b, MekanismBlocks.QIO_DRIVE_ARRAY.getBlock().defaultBlockState());
        TileEntityQIODriveArray first = (TileEntityQIODriveArray) test.getBlockEntity(a);
        TileEntityQIODriveArray second = (TileEntityQIODriveArray) test.getBlockEntity(b);
        test.assertTrue(identity("qio_stock", first) == null, "Unlinked QIO endpoint is available");
        UUID owner = UUID.fromString("00000000-0000-4000-8000-000000000001");
        UUID other = UUID.fromString("00000000-0000-4000-8000-000000000002");
        var shared = new FrequencyIdentity("QuestweftTest", false);
        var distinct = new FrequencyIdentity("QuestweftTest", false);
        try {
            first.setFrequency(FrequencyType.QIO, shared, owner);
            second.setFrequency(FrequencyType.QIO, shared, owner);
            for (String metric : new String[]{"qio_stock", "qio_capacity", "qio_types", "qio_drives", "qio_type_capacity"}) {
                Object key = identity(metric, first);
                test.assertTrue(key != null && key == identity(metric, second), "Shared QIO frequency counted twice");
            }
            test.assertTrue(identity("machine_active", first) != identity("machine_active", second), "Local tasks merged");
            var drive = first.getDriveSlots().get(0);
            drive.setStack(new ItemStack(mekanism.common.registries.MekanismItems.BASE_QIO_DRIVE.asItem()));
            var stock = (mekanism.common.content.qio.QIOFrequency) identity("qio_stock", second);
            ItemStack sample = new ItemStack(Items.IRON_INGOT);
            test.assertTrue(stock.getAllDrives().size() == 1 && stock.getTotalItemCountCapacity() > 0, "QIO drive not registered");
            test.assertTrue(stock.massInsert(sample, 64, Action.SIMULATE) == 64 && stock.getTotalItemCount() == 0,
                    "Simulated QIO insertion mutated stock");
            test.assertTrue(stock.massInsert(sample, 64, Action.EXECUTE) == 64 &&
                    stock.massExtract(sample, 10, Action.EXECUTE) == 10 && stock.getTotalItemCount() == 54, "QIO item balance");
            var removed = drive.extractItem(1, Action.EXECUTE, AutomationType.MANUAL);
            test.assertTrue(!removed.isEmpty() && stock.getTotalItemCount() == 0 && stock.getAllDrives().isEmpty(), "Stale removed QIO drive");
            drive.setStack(removed);
            test.assertTrue(stock.getTotalItemCount() == 54, "Reinstalled QIO drive lost or duplicated stock");
            System.out.println("Questweft QIO drive removal and restoration passed");
            second.setFrequency(FrequencyType.QIO, distinct, other);
            test.assertTrue(identity("qio_stock", second) != null && identity("qio_stock", first) != identity("qio_stock", second),
                    "Independent private frequencies with the same name merged");
            first.removeFrequency(FrequencyType.QIO, shared, owner);
            test.assertTrue(identity("qio_stock", first) == null, "Removed QIO frequency still available");
        } finally {
            first.removeFrequency(FrequencyType.QIO, shared, owner);
            second.removeFrequency(FrequencyType.QIO, distinct, other);
        }
    }

    private static void networkTopology(GameTestHelper test) {
        var left = new BlockPos(0, 1, 1);
        var middle = left.east();
        var right = middle.east();
        for (var pos : new BlockPos[]{left, middle, right}) {
            test.setBlock(pos, MekanismBlocks.BASIC_UNIVERSAL_CABLE.getBlock().defaultBlockState());
            test.setBlock(pos.above(), MekanismBlocks.BASIC_PRESSURIZED_TUBE.getBlock().defaultBlockState());
            test.setBlock(pos.below(), MekanismBlocks.BASIC_LOGISTICAL_TRANSPORTER.getBlock().defaultBlockState());
        }
        test.runAfterDelay(15, () -> {
            var a = identity("cable_nodes", test.getBlockEntity(left));
            test.assertTrue(a instanceof mekanism.common.content.network.EnergyNetwork energy
                    && energy.transmittersSize() == 3 && energy.getCapacityAsFloatingLong().longValue() > 0
                    && a == identity("cable_capacity", test.getBlockEntity(right)), "Cable network mismatch");
            test.assertTrue(identity("pipe_transfer", test.getBlockEntity(left)) == null, "Cable counted as a pipe");
            var tube = identity("tube_transfer", test.getBlockEntity(left.above()));
            test.assertTrue(tube instanceof mekanism.common.content.network.BoxedChemicalNetwork chemical
                    && chemical.transmittersSize() == 3 && tube == identity("tube_capacity", test.getBlockEntity(right.above())),
                    "Tube network mismatch");
            var transport = identity("transporter_nodes", test.getBlockEntity(left.below()));
            test.assertTrue(transport instanceof mekanism.common.content.network.InventoryNetwork inventory
                    && inventory.transmittersSize() == 3 && transport == identity("transporter_nodes", test.getBlockEntity(right.below())),
                    "Transport network mismatch");
            test.setBlock(middle, Blocks.AIR);
        });
        test.runAfterDelay(35, () -> {
            var a = identity("cable_nodes", test.getBlockEntity(left));
            var b = identity("cable_nodes", test.getBlockEntity(right));
            test.assertTrue(a != null && b != null && a != b, "Cable split retained shared identity");
            test.setBlock(middle, MekanismBlocks.BASIC_UNIVERSAL_CABLE.getBlock().defaultBlockState());
        });
        test.runAfterDelay(55, () -> {
            var a = identity("cable_nodes", test.getBlockEntity(left));
            test.assertTrue(a != null && a == identity("cable_nodes", test.getBlockEntity(right)), "Cable merge left stale identity");
            System.out.println("Questweft cable split/merge, tube and transporter shared identities passed");
            test.succeed();
        });
    }

    private static void pipeThroughput(GameTestHelper test) {
        var inlet = new BlockPos(0, 1, 1);
        var outlet = inlet.east();
        var sink = outlet.east();
        test.setBlock(inlet, MekanismBlocks.BASIC_MECHANICAL_PIPE.getBlock().defaultBlockState());
        test.setBlock(outlet, MekanismBlocks.BASIC_MECHANICAL_PIPE.getBlock().defaultBlockState());
        test.setBlock(sink, MekanismBlocks.BASIC_FLUID_TANK.getBlock().defaultBlockState());
        test.runAfterDelay(15, () -> {
            var network = (mekanism.common.content.network.FluidNetwork) identity("pipe_transfer", test.getBlockEntity(inlet));
            test.assertTrue(network != null && network == identity("pipe_nodes", test.getBlockEntity(outlet))
                    && network.transmittersSize() == 2 && network.getPrevTransferAmount() == 0, "Unexpected idle pipe state");
            var water = new net.minecraftforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 250);
            network.fluidTank.setStack(water);
            test.assertTrue(network.getPrevTransferAmount() == 0, "Stock changed transfer reading");
            test.runAfterDelay(1, () -> {
                mekanism.common.tile.TileEntityFluidTank tank = (mekanism.common.tile.TileEntityFluidTank) test.getBlockEntity(sink);
                test.assertTrue(network.getPrevTransferAmount() == 250 && tank.fluidTank.getFluidAmount() == 250, "Pipe delivery mismatch");
                test.runAfterDelay(2, () -> {
                    test.assertTrue(network.getPrevTransferAmount() == 0, "Stale pipe output");
                    System.out.println("Questweft pipe delivered 250 mB then returned to idle");
                    test.succeed();
                });
            });
        });
    }
}
