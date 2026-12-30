package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.api.Metrics;
import mekanism.api.Action;
import mekanism.api.inventory.AutomationType;
import mekanism.api.math.FloatingLong;
import mekanism.common.registries.MekanismBlocks;
import mekanism.common.tile.multiblock.TileEntityInductionCasing;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import dev.nstut.questweft.api.EditorRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.MainMenuScreen;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.*;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;
import mekanism.common.tile.multiblock.TileEntitySPSCasing;
import mekanism.common.content.matrix.MatrixMultiblockData;
import mekanism.common.content.sps.SPSMultiblockData;
import mekanism.common.content.boiler.BoilerMultiblockData;
import mekanism.common.content.evaporation.EvaporationMultiblockData;

/** Creates a disposable flat world on a development client. Never packaged. */
@Mod.EventBusSubscriber(modid = "questweft_mekanism", value = Dist.CLIENT)
public final class LegacyStructureTest {
    private static boolean launched;
    private static volatile boolean passed;
    private static int menuTicks;

    @SubscribeEvent
    public static void client(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (passed) {
            mc.stop();
            return;
        }
        if (!launched && mc.screen instanceof MainMenuScreen && ++menuTicks > 20) {
            launched = true;
            net.minecraft.util.registry.DynamicRegistries.Impl regs =
                    net.minecraft.util.registry.DynamicRegistries.builtin();
            Properties props = new Properties();
            props.setProperty("level-type", "flat");
            props.setProperty("generate-structures", "false");
            mc.createLevel(
                    "structures-" + System.currentTimeMillis(),
                    new WorldSettings(
                            "Factory",
                            GameType.CREATIVE,
                            false,
                            Difficulty.PEACEFUL,
                            true,
                            new GameRules(),
                            net.minecraft.util.datafix.codec.DatapackCodec.DEFAULT),
                    regs,
                    net.minecraft.world.gen.settings.DimensionGeneratorSettings.create(
                            regs, props));
        }
    }

    @SubscribeEvent
    public static void server(TickEvent.WorldTickEvent event) throws Exception {
        if (launched
                && !passed
                && event.world instanceof ServerWorld
                && event.phase == TickEvent.Phase.END
                && event.world.dimension() == World.OVERWORLD
                && !event.world.players().isEmpty()) run((ServerWorld) event.world);
    }


    private static int tick;
    private static final Map<Integer, List<Runnable>> steps = new HashMap<>();
    private static void run(ServerWorld level) {
        if (tick == 0) {
            BlockPos base = level.players().get(0).blockPosition().above(5);
            spsTransactions(new Scene(level, base));
            boilerSteam(new Scene(level, base.east(9)));
            evaporation(new Scene(level, base.south(9)));
            inductionMatrixScope(new Scene(level, base.east(9).south(9)));
        }
        for (Runnable step : steps.getOrDefault(tick, Collections.emptyList())) step.run();
        if (++tick == 170) {
            System.out.println("QUESTWEFT_STRUCTURES_16_OK");
            passed = true;
        }
    }

    private static final class Scene {
        final ServerWorld world;
        final BlockPos origin;
        Scene(ServerWorld world, BlockPos origin) { this.world = world; this.origin = origin; }
        void setBlock(BlockPos pos, BlockState state) { world.setBlockAndUpdate(origin.offset(pos), state); }
        void setBlock(BlockPos pos, Block block) { setBlock(pos, block.defaultBlockState()); }
        TileEntity getBlockEntity(BlockPos pos) { return world.getBlockEntity(origin.offset(pos)); }
        ServerWorld getLevel() { return world; }
        void runAfterDelay(int delay, Runnable step) { steps.computeIfAbsent(delay, k -> new ArrayList<>()).add(step); }
        void assertTrue(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    }

    private static Object identity(String metric, TileEntity target) {
        return Metrics.identity(new ResourceLocation(LegacyMetrics.ID, metric), target);
    }

    public static void spsTransactions(Scene test) {
        BlockPos feed = new BlockPos(0, 3, 3);
        List<TileEntitySPSCasing> shell = new java.util.ArrayList<mekanism.common.tile.multiblock.TileEntitySPSCasing>();
        for (BlockPos cursor : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(6, 6, 6))) {
            int x = Math.abs(cursor.getX() - 3), y = Math.abs(cursor.getY() - 3), z = Math.abs(cursor.getZ() - 3);
            if (Math.max(x, Math.max(y, z)) != 3 || x + y + z > 7) continue;
            BlockPos pos = cursor.immutable();
            test.setBlock(pos, pos.equals(feed) ? MekanismBlocks.SPS_PORT.getBlock().defaultBlockState() : MekanismBlocks.SPS_CASING.getBlock().defaultBlockState());
            shell.add((mekanism.common.tile.multiblock.TileEntitySPSCasing) test.getBlockEntity(pos));
        }
        test.setBlock(feed.east(), MekanismBlocks.SUPERCHARGED_COIL.getBlock().defaultBlockState());
        mekanism.common.tile.multiblock.TileEntitySPSPort port = (mekanism.common.tile.multiblock.TileEntitySPSPort) test.getBlockEntity(feed);
        mekanism.api.energy.IEnergyContainer energy = port.getEnergyContainers(null).get(0);
        int amount = mekanism.common.config.MekanismConfig.general.spsInputPerAntimatter.get();
        test.runAfterDelay(50, () -> {
            SPSMultiblockData data = port.getMultiblock();
            test.assertTrue(data.isFormed(), "Block-built SPS failed formation");
            List<TileEntitySPSCasing> masters = shell.stream().filter(c -> c.isMaster()).collect(java.util.stream.Collectors.toList());
            test.assertTrue(masters.size() == 1, "SPS must elect one source");
            TileEntitySPSCasing spsSource = masters.get(0);
            test.assertTrue(identity("sps_antimatter", port) == data && identity("sps_formed", spsSource) == data,
                    "SPS endpoints disagree");
            data.inputTank.setStack(new mekanism.api.chemical.gas.GasStack(mekanism.common.registries.MekanismGases.POLONIUM, amount));
        });
        test.runAfterDelay(75, () -> {
            SPSMultiblockData data = port.getMultiblock();
            SpsWindow rates = ((SpsWindow.Source)data).questweft$window();
            test.assertTrue(rates.read(test.getLevel().getGameTime(), true) == 0,
                    "Unpowered stock counted as production");
            energy.setEnergy(energy.getMaxEnergy());
        });
        test.runAfterDelay(80, () -> {
            SPSMultiblockData data = port.getMultiblock();
            SpsWindow rates = ((SpsWindow.Source)data).questweft$window();
            test.assertTrue(data.outputTank.getStored() == 1 && data.inputTank.isEmpty(), "Coil failed conversion");
            data.outputTank.setEmpty();
            long now = test.getLevel().getGameTime();
            test.assertTrue(rates.read(now, false) == amount && rates.read(now, true) == 1, "SPS output removal erased history");
        });
        test.runAfterDelay(110, () -> {
            SpsWindow rates = ((SpsWindow.Source)port.getMultiblock()).questweft$window();
            test.assertTrue(rates.read(test.getLevel().getGameTime(), true) == 0,
                    "Idle SPS replayed a transaction");
            test.setBlock(new BlockPos(6, 6, 3), Blocks.AIR);
        });
        test.runAfterDelay(150, () -> {
            test.assertTrue(!port.getMultiblock().isFormed() && identity("sps_antimatter", port) == null,
                    "Broken SPS still counted");
            System.out.println("Questweft block-built SPS reaction and removal passed");
        });
    }

    public static void boilerSteam(Scene test) {
        for (BlockPos cursor : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(4, 4, 4))) {
            BlockPos p = cursor.immutable();
            if (p.getX() % 4 == 0 || p.getZ() % 4 == 0 || p.getY() % 4 == 0) {
                test.setBlock(p, MekanismBlocks.BOILER_CASING.getBlock().defaultBlockState());
            } else if (p.getY() == 2) test.setBlock(p, MekanismBlocks.PRESSURE_DISPERSER.getBlock().defaultBlockState());
        }
        test.setBlock(new BlockPos(2, 1, 2), MekanismBlocks.SUPERHEATING_ELEMENT.getBlock().defaultBlockState());
        mekanism.common.tile.multiblock.TileEntityBoilerCasing casing = (mekanism.common.tile.multiblock.TileEntityBoilerCasing) test.getBlockEntity(BlockPos.ZERO);
        test.runAfterDelay(50, () -> {
            BoilerMultiblockData data = casing.getMultiblock();
            test.assertTrue(data.isFormed() && data.superheatingElements == 1, "Boiler formation failed");
            test.assertTrue(identity("boiler_steam", casing) == data, "Missing boiler identity");
            data.waterTank.setStack(new net.minecraftforge.fluids.FluidStack(net.minecraft.fluid.Fluids.WATER, 1000));
        });
        test.runAfterDelay(60, () -> {
            BoilerMultiblockData data = casing.getMultiblock();
            test.assertTrue(data.steamTank.isEmpty(), "Cold boiler generated steam");
            data.heatCapacitor.setHeat(1500 * data.heatCapacitor.getHeatCapacity());
        });
        test.runAfterDelay(85, () -> {
            BoilerMultiblockData data = casing.getMultiblock();
            test.assertTrue(data.steamTank.getStored() > 0 && data.waterTank.getFluidAmount() < 1000, "Boiler failed to produce steam");
            // 10.1 can miss a non-adjacent interior change. Breach the actual casing.
            test.setBlock(new BlockPos(0, 1, 0), Blocks.AIR);
        });
        test.runAfterDelay(130, () -> {
            test.assertTrue(!casing.getMultiblock().isFormed() && identity("boiler_steam", casing) == null,
                    "Broken casing retained boiler identity");
            System.out.println("Questweft boiler steam and invalidation passed");
        });
    }

    public static void evaporation(Scene test) {
        BlockPos controller = new BlockPos(1, 1, 0);
        for (BlockPos cursor : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(3, 4, 3))) {
            BlockPos p = cursor.immutable();
            if (p.getX() % 3 == 0 || p.getZ() % 3 == 0 || p.getY() == 0)
                test.setBlock(p, p.equals(controller) ? MekanismBlocks.THERMAL_EVAPORATION_CONTROLLER.getBlock().defaultBlockState()
                        : MekanismBlocks.THERMAL_EVAPORATION_BLOCK.getBlock().defaultBlockState());
        }
        mekanism.common.tile.multiblock.TileEntityThermalEvaporationController tile = (mekanism.common.tile.multiblock.TileEntityThermalEvaporationController) test.getBlockEntity(controller);
        test.runAfterDelay(50, () -> {
            EvaporationMultiblockData data = tile.getMultiblock();
            test.assertTrue(data.isFormed() && data.height() == 5, "Evaporation tower did not form");
            test.assertTrue(identity("evaporation_output", tile) == data, "Missing evaporation identity");
            data.inputTank.setStack(new net.minecraftforge.fluids.FluidStack(net.minecraft.fluid.Fluids.WATER, 10000));
            data.heatCapacitor.setHeat(2000 * data.heatCapacitor.getHeatCapacity());
        });
        test.runAfterDelay(110, () -> {
            EvaporationMultiblockData data = tile.getMultiblock();
            test.assertTrue(data.outputTank.getFluidAmount() > 0 && data.inputTank.getFluidAmount() < 10000, "No evaporation");
            test.setBlock(BlockPos.ZERO, Blocks.AIR);
        });
        test.runAfterDelay(160, () -> {
            test.assertTrue(!tile.getMultiblock().isFormed() && identity("evaporation_output", tile) == null,
                    "Stale brine after dismantling");
            System.out.println("Questweft evaporation and invalidation passed");
        });
    }

    public static void inductionMatrixScope(Scene test) {
        BlockPos a = new BlockPos(0, 1, 1);
        BlockPos b = new BlockPos(3, 1, 1);
        BlockPos provider = new BlockPos(2, 1, 1);
        BlockPos cell = new BlockPos(1, 1, 1);
        BlockPos frame = new BlockPos(1, 2, 1);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(3, 2, 2))) {
            BlockState block = pos.equals(cell) ? MekanismBlocks.BASIC_INDUCTION_CELL.getBlock().defaultBlockState()
                    : pos.equals(provider) ? MekanismBlocks.BASIC_INDUCTION_PROVIDER.getBlock().defaultBlockState()
                    : pos.equals(a) || pos.equals(b) ? MekanismBlocks.INDUCTION_PORT.getBlock().defaultBlockState()
                    : MekanismBlocks.INDUCTION_CASING.getBlock().defaultBlockState();
            test.setBlock(pos.immutable(), block);
        }
        TileEntityInductionCasing first = (TileEntityInductionCasing) test.getBlockEntity(a);
        TileEntityInductionCasing second = (TileEntityInductionCasing) test.getBlockEntity(b);
        test.runAfterDelay(40, () -> {
            test.assertTrue(EditorRules.isFlag(new ResourceLocation("questweft_mekanism:machine_active"))
                    && !EditorRules.isFlag(new ResourceLocation("questweft_mekanism:factory_lanes")), "Boolean target constraints");
            EditorRules.Rule machine = EditorRules.forMetric(new ResourceLocation(LegacyMetrics.ID, "machine_active"));
            test.assertTrue(machine.problem("mekanism:crusher").isEmpty()
                    && machine.problem("minecraft:stone").equals("questweft.editor.machine"), "Machine target filter");
            MatrixMultiblockData matrix = first.getMultiblock();
            test.assertTrue(matrix.isFormed() && matrix.getStorageCap().longValue() > 0, "Matrix did not form");
            test.assertTrue(matrix.getCellCount() == 1 && matrix.getProviderCount() == 1, "Incorrect installed hardware");
            test.assertTrue(matrix.getTransferCap().longValue() > 0 && matrix.getEnergy().longValue() == 0, "Incorrect provider limit or initial charge");
            for (String metric : new String[]{"matrix_cells", "matrix_providers", "matrix_transfer", "matrix_energy",
                    "matrix_capacity", "matrix_formed", "matrix_input", "matrix_output",
                    "matrix_capacity_fe", "energy_stored"}) {
                test.assertTrue(identity(metric, first) == matrix && identity(metric, second) == matrix,
                        "Duplicate matrix measurement for " + metric);
            }
            // Mekanism 10.1 cells have no link to their parent. Only the matrix is eligible.
            TileEntity physicalCell = test.getBlockEntity(cell);
            test.assertTrue(physicalCell instanceof mekanism.common.tile.multiblock.TileEntityInductionCell
                    && identity("energy_stored", physicalCell) == null, "Standalone cell must be excluded");
            mekanism.api.energy.IEnergyContainer storage = matrix.getEnergyContainer();
            test.assertTrue(storage.insert(FloatingLong.create(8192), Action.SIMULATE, AutomationType.EXTERNAL).longValue() == 0 && matrix.getEnergy().longValue() == 0,
                    "Simulated matrix charge mutated storage");
            test.assertTrue(storage.insert(FloatingLong.create(8192), Action.EXECUTE, AutomationType.EXTERNAL).longValue() == 0, "Matrix rejected input");
        });
        test.runAfterDelay(43, () -> {
            MatrixMultiblockData matrix = second.getMultiblock();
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
                Metrics.Result<Object> broken = Metrics.inspect(() -> identity(metric, first));
                test.assertTrue(broken.value() == null && broken.reason() == Metrics.Failure.STRUCTURE,
                        "Missing structure failure for " + metric);
            }
            test.setBlock(frame, MekanismBlocks.INDUCTION_CASING.getBlock().defaultBlockState());
        });
        test.runAfterDelay(120, () -> {
            test.assertTrue(first.getMultiblock().isFormed() && first.getMultiblock().getEnergy().longValue() == 5120,
                    "Stored charge lost or duplicated on reformation");
            Metrics.Result<Object> repaired = Metrics.inspect(() -> identity("matrix_energy", first));
            test.assertTrue(repaired.reason() == Metrics.Failure.UNKNOWN && repaired.value() == first.getMultiblock()
                    && identity("matrix_energy", second) == first.getMultiblock(), "Reformed ports report separate structures");
            test.assertTrue(identity("energy_stored", first) == first.getMultiblock()
                    && identity("energy_stored", second) == first.getMultiblock()
                    && identity("energy_stored", test.getBlockEntity(cell)) == null,
                    "Cell or port became an independent energy source after reformation");
            System.out.println("Questweft reformed matrix 5120 J, both ports shared, internal cell excluded");
        });
    }

}
