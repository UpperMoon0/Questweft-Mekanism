package dev.nstut.questweft.mekanism;

import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.nstut.questweft.api.Metrics;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import mekanism.api.chemical.gas.GasStack;
import mekanism.api.math.FloatingLong;
import mekanism.common.content.network.BoxedChemicalNetwork;
import mekanism.common.content.network.EnergyNetwork;
import mekanism.common.content.network.FluidNetwork;
import mekanism.common.content.network.InventoryNetwork;
import mekanism.common.lib.frequency.Frequency.FrequencyIdentity;
import mekanism.common.lib.frequency.FrequencyType;
import mekanism.common.registries.MekanismBlocks;
import mekanism.common.registries.MekanismGases;
import mekanism.common.registries.MekanismItems;
import mekanism.common.tile.qio.TileEntityQIODriveArray;
import mekanism.common.tile.qio.TileEntityQIOExporter;
import mekanism.common.tile.qio.TileEntityQIOImporter;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

/** Dedicated, disposable worlds only. Compiled exclusively with -Pacceptance. */
@EventBusSubscriber(modid = QuestweftMekanism.ID)
public final class TransitRestart {
    private static final Path MARKER = Path.of("questweft-transit-test");
    private static final UUID OWNER = UUID.fromString("7bbdb0b1-1967-335b-be5d-3c1a10fe3328");
    private static final UUID RIVAL = UUID.fromString("825aeb94-1e3d-361c-9365-6e51a5ac3ebb");
    private static final BlockPos EDGE = new BlockPos(2047, 100, 32);
    private static final BlockPos DRIVE = EDGE.south(5);
    private static final BlockPos INPUT = DRIVE.west(2);
    private static final BlockPos OUTPUT = DRIVE.east(2);
    private static int tick, reload;
    private static String phase;

    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    private static void force(ServerLevel level, boolean on) {
        for (int x = 127; x <= 128; x++) level.setChunkForced(x, 2, on);
    }

    private static void install(ServerLevel level) {
        var file = ServerQuestFile.INSTANCE;
        file.getOrCreateTeamData(OWNER);
        file.getOrCreateTeamData(RIVAL);
        var chapter = new Chapter(63900, file, file.getDefaultChapterGroup());
        chapter.onCreated();
        var quest = new Quest(63901, chapter);
        quest.onCreated();
        TransferChecks.task(quest, 63902, "qio_import");
        TransferChecks.task(quest, 63903, "qio_export");
        file.refreshIDMap();
        var key = new FrequencyIdentity("Crossing", false);
        level.setBlockAndUpdate(DRIVE, MekanismBlocks.QIO_DRIVE_ARRAY.getBlock().defaultBlockState());
        level.setBlockAndUpdate(INPUT, MekanismBlocks.QIO_IMPORTER.getBlock().defaultBlockState());
        level.setBlockAndUpdate(OUTPUT, MekanismBlocks.QIO_EXPORTER.getBlock().defaultBlockState());
        var drive = (TileEntityQIODriveArray) level.getBlockEntity(DRIVE);
        var importer = (TileEntityQIOImporter) level.getBlockEntity(INPUT);
        var exporter = (TileEntityQIOExporter) level.getBlockEntity(OUTPUT);
        for (var pos : new BlockPos[]{DRIVE, INPUT, OUTPUT}) {
            var tile = (mekanism.common.tile.base.TileEntityMekanism) level.getBlockEntity(pos);
            tile.setOwnerUUID(OWNER);
            tile.setFrequency(FrequencyType.QIO, key, OWNER);
            TransferChecks.link(level.getServer(), OWNER, tile);
        }
        drive.getDriveSlots().get(0).setStack(new ItemStack(MekanismItems.BASE_QIO_DRIVE.asItem()));
        var from = INPUT.relative(importer.getDirection().getOpposite());
        var to = OUTPUT.relative(exporter.getDirection().getOpposite());
        level.setBlockAndUpdate(from, Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(to, Blocks.BARREL.defaultBlockState());
        var source = (BarrelBlockEntity) level.getBlockEntity(from);
        var sink = (BarrelBlockEntity) level.getBlockEntity(to);
        source.setItem(0, new ItemStack(Items.IRON_INGOT, 12));
        for (int i = 0; i < sink.getContainerSize(); i++) sink.setItem(i, new ItemStack(Items.STONE, 64));
        if (!importer.getImportWithoutFilter()) importer.toggleImportWithoutFilter();
        if (!exporter.getExportWithoutFilter()) exporter.toggleExportWithoutFilter();
        for (var pos : new BlockPos[]{EDGE, EDGE.east()}) {
            level.setBlockAndUpdate(pos, MekanismBlocks.BASIC_UNIVERSAL_CABLE.getBlock().defaultBlockState());
            level.setBlockAndUpdate(pos.above(2), MekanismBlocks.BASIC_PRESSURIZED_TUBE.getBlock().defaultBlockState());
            level.setBlockAndUpdate(pos.above(4), MekanismBlocks.BASIC_MECHANICAL_PIPE.getBlock().defaultBlockState());
            level.setBlockAndUpdate(pos.above(6), MekanismBlocks.BASIC_LOGISTICAL_TRANSPORTER.getBlock().defaultBlockState());
        }
        file.markDirty();
        file.saveNow();
    }

    private static Object network(ServerLevel level, int up, String metric) {
        var id = ResourceLocation.parse("questweft_mekanism:" + metric);
        var pos = EDGE.above(up);
        var left = Metrics.identity(id, level.getBlockEntity(pos));
        check(left != null && left == Metrics.identity(id, level.getBlockEntity(pos.east())), "Split " + metric);
        return left;
    }

    private static BarrelBlockEntity audit(ServerLevel level, boolean feed, boolean delivered) {
        var cable = (EnergyNetwork) network(level, 0, "cable_nodes");
        var tube = (BoxedChemicalNetwork) network(level, 2, "tube_nodes");
        var pipe = (FluidNetwork) network(level, 4, "pipe_nodes");
        var transport = (InventoryNetwork) network(level, 6, "transporter_nodes");
        check(cable.transmittersSize() == 2 && pipe.transmittersSize() == 2
                && tube.transmittersSize() == 2 && transport.transmittersSize() == 2, "Network size");
        if (feed) {
            cable.energyContainer.setEnergy(FloatingLong.create(500));
            pipe.fluidTank.setStack(new FluidStack(Fluids.WATER, 250));
            tube.getGasTanks(null).get(0).setStack(new GasStack(MekanismGases.HYDROGEN, 100));
        }
        long energy = cable.getBuffer().longValue();
        long gas = tube.getBuffer().getChemicalStack().getAmount();
        int water = pipe.getBuffer().getAmount();
        var file = ServerQuestFile.INSTANCE;
        var team = file.getOrCreateTeamData(OWNER);
        var rival = file.getOrCreateTeamData(RIVAL);
        var drive = (TileEntityQIODriveArray) level.getBlockEntity(DRIVE);
        var exporter = (TileEntityQIOExporter) level.getBlockEntity(OUTPUT);
        var sink = (BarrelBlockEntity) level.getBlockEntity(OUTPUT.relative(exporter.getDirection().getOpposite()));
        var stock = drive.getQIOFrequency();
        System.out.println("TRANSIT_QIO drive=" + stock + " exporter=" + exporter.getQIOFrequency()
                + " owners=" + drive.getOwnerUUID() + "/" + exporter.getOwnerUUID());
        check(stock != null && stock == exporter.getQIOFrequency(), "QIO identity not restored");
        long imported = team.getProgress(file.getTask(63902));
        long exported = team.getProgress(file.getTask(63903));
        System.out.println("TRANSIT_BALANCE " + phase + " tick=" + tick + " J/H2/water=" + energy + "/" + gas + "/" + water
                + " drive=" + stock.getTotalItemCount() + " destination=" + sink.getItem(0) + " counters=" + imported + "/" + exported);
        check(energy == 500 && gas == 100 && water == 250, "Transmission buffer lost or duplicated");
        check(imported == 12 && exported == (delivered ? 12 : 0) && stock.getTotalItemCount() == (delivered ? 0 : 12)
                && (delivered ? sink.getItem(0).is(Items.IRON_INGOT) && sink.getItem(0).getCount() == 12
                : sink.getItem(0).is(Items.STONE)), "Inventory or transfer count");
        check(rival.getProgress(file.getTask(63902)) == 0 && rival.getProgress(file.getTask(63903)) == 0, "Rival credit");
        return sink;
    }

    @SubscribeEvent public static void run(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || tick < 0) return;
        if (phase == null && !Files.isRegularFile(MARKER)) { tick = -1; return; }
        try {
            var server = event.getServer();
            var level = server.overworld();
            if (++tick == 1) {
                check(server.isDedicatedServer() && !server.usesAuthentication(), "Disposable offline world required");
                phase = Files.readString(MARKER).trim();
                check(phase.equals("before") || phase.equals("after"), "Unknown phase");
            }
            if (tick == 10) force(level, true);
            boolean before = phase.equals("before");
            if (tick == 30 && before) install(level);
            if (tick == 120) {
                var sink = audit(level, before, false);
                if (before) force(level, false);
                else sink.setItem(0, ItemStack.EMPTY);
            }
            if (before && tick > 120 && reload == 0 && !level.hasChunk(127, 2) && !level.hasChunk(128, 2)) {
                System.out.println("TRANSIT_UNLOADED both chunks absent tick=" + tick);
                reload = tick;
            }
            if (before && reload > 0 && tick == reload + 60) {
                check(!level.hasChunk(127, 2) && !level.hasChunk(128, 2), "Transient unload");
                force(level, true);
            }
            if (tick > 750) throw new AssertionError("Unload timeout");
            if ((before && reload != 0 && tick == reload + 160) || (!before && tick == 240)) {
                audit(level, false, !before);
                force(level, false);
                server.saveEverything(true, true, true);
                System.out.println("TRANSIT_PASS " + phase);
                tick = -1;
                server.halt(false);
            }
        } catch (Throwable error) {
            error.printStackTrace();
            Runtime.getRuntime().halt(72);
        }
    }
}
