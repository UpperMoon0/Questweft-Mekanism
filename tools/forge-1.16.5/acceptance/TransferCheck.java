package dev.nstut.questweft;

import dev.ftb.mods.ftbquests.quest.*;
import dev.ftb.mods.ftbquests.quest.task.*;
import dev.nstut.questweft.api.Metrics;
import mekanism.common.content.qio.QIOFrequency;
import mekanism.common.lib.frequency.Frequency.FrequencyIdentity;
import mekanism.common.lib.frequency.FrequencyType;
import mekanism.common.lib.transmitter.ConnectionType;
import mekanism.common.registries.MekanismBlocks;
import mekanism.common.registries.MekanismItems;
import mekanism.common.tile.qio.*;
import mekanism.common.tile.machine.TileEntityDigitalMiner;
import mekanism.common.tile.transmitter.TileEntityTransmitter;
import net.minecraft.block.Blocks;
import net.minecraft.item.*;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.BarrelTileEntity;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.server.ServerLifecycleHooks;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.UUID;

/** Test subscriber included only in the temporary project. */
@Mod.EventBusSubscriber(modid = "questweft_mekanism")
public final class TransferCheck {
    private static final BlockPos DRIVE = new BlockPos(3, 100, 3), IN = DRIVE.east(3), OUT = IN.east(3);
    private static final BlockPos PIPE = new BlockPos(15, 100, 11);
    private static final UUID A = id("WeftA"), B = id("WeftB");
    private static Task qio, transport, mined;
    private static final BlockPos MINER = new BlockPos(6, 100, 12);
    private static TileEntityDigitalMiner miner;
    private static BarrelTileEntity from, to, source, target;
    private static TileEntityQIODriveArray array;
    private static final boolean RESTORED = Boolean.getBoolean("q16.resume");
    private static int time, finished, firstDrop;
    private static boolean done, rejected, returned, redirected;
    private static BarrelTileEntity alternate;

    private static UUID id(String s) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + s).getBytes(StandardCharsets.UTF_8));
    }
    private static void check(boolean valid, String why) {
        if (!valid) throw new AssertionError(why);
    }
    private static Task task(Quest q, long id, String output) {
        Task t = TaskType.createTask(q, id >= 0x762005 ? "questweft:item_production" : "questweft:item_throughput");
        t.id = id;
        CompoundNBT tag = new CompoundNBT();
        tag.putLong("count", id == 0x762008 ? 1 : 500);
        tag.putString("scope", "LINKED");
        tag.putString("output", output);
        t.readData(tag);
        t.onCreated();
        return t;
    }
    private static BarrelTileEntity barrel(ServerWorld w, BlockPos pos, boolean full) {
        w.setBlock(pos, Blocks.BARREL.defaultBlockState(), 3);
        BarrelTileEntity b = (BarrelTileEntity)w.getBlockEntity(pos);
        if (full) for (int i=0; i<b.getContainerSize(); i++) b.setItem(i, new ItemStack(Items.DIRT, 64));
        return b;
    }
    private static void build(ServerWorld w, ServerQuestFile f) {
        Chapter ch = new Chapter(f, f.defaultChapterGroup);
        ch.id = 0x762001;
        ch.onCreated();
        Quest q = new Quest(ch);
        q.id = 0x762002;
        q.onCreated();
        qio = task(q, 0x762003, "minecraft:bread");
        transport = task(q, 0x762004, "minecraft:iron_ingot");
        mined = task(q, 0x762005, "minecraft:diamond");
        task(q, 0x762006, "minecraft:redstone");
        Quest first = new Quest(ch);
        first.id = 0x762007;
        first.onCreated();
        task(first, 0x762008, "minecraft:redstone");
        Quest dependent = new Quest(ch);
        dependent.id = 0x762009;
        dependent.dependencies.add(first);
        dependent.onCreated();
        task(dependent, 0x76200A, "minecraft:redstone");
        f.refreshIDMap();
        f.save();

        boolean generators = ModList.get().isLoaded("mekanismgenerators");
        for (String key : new String[]{"fusion_deuterium", "fusion_tritium", "fusion_water", "fusion_steam",
                "fission_water", "fission_coolant", "fission_heated", "turbine_production", "turbine_steam"})
            check((TaskType.createTask(q, "questweft_mekanism:" + key) != null) == generators, key);
        System.out.println("Q16_START generators=" + generators + " gated=9");
        w.setBlock(DRIVE, MekanismBlocks.QIO_DRIVE_ARRAY.getBlock().defaultBlockState(), 3);
        w.setBlock(IN, MekanismBlocks.QIO_IMPORTER.getBlock().defaultBlockState(), 3);
        w.setBlock(OUT, MekanismBlocks.QIO_EXPORTER.getBlock().defaultBlockState(), 3);
        array = (TileEntityQIODriveArray)w.getBlockEntity(DRIVE);
        TileEntityQIOImporter input = (TileEntityQIOImporter)w.getBlockEntity(IN);
        TileEntityQIOExporter output = (TileEntityQIOExporter)w.getBlockEntity(OUT);
        from = barrel(w, IN.relative(input.getDirection().getOpposite()), false);
        to = barrel(w, OUT.relative(output.getDirection().getOpposite()), true);
        for (TileEntityQIOComponent tile : new TileEntityQIOComponent[]{array, input, output}) {
            tile.getSecurity().setOwnerUUID(A);
            tile.setFrequency(FrequencyType.QIO, new FrequencyIdentity("Q16Checks", false), A);
        }
        if (!input.getImportWithoutFilter()) input.toggleImportWithoutFilter();
        if (!output.getExportWithoutFilter()) output.toggleExportWithoutFilter();
        array.getDriveSlots().get(0).setStack(new ItemStack(MekanismItems.BASE_QIO_DRIVE.get()));

        source = barrel(w, PIPE.west(), false);
        target = barrel(w, PIPE.east(2), true);
        for (BlockPos p : new BlockPos[]{PIPE, PIPE.east()})
            w.setBlock(p, MekanismBlocks.BASIC_LOGISTICAL_TRANSPORTER.getBlock().defaultBlockState(), 3);
        TileEntityTransmitter tube = (TileEntityTransmitter)w.getBlockEntity(PIPE);
        tube.getTransmitter().setConnectionTypeRaw(Direction.WEST, ConnectionType.PULL);
        tube.getTransmitter().refreshConnections();
        w.setBlock(MINER, MekanismBlocks.DIGITAL_MINER.getBlock().defaultBlockState(), 3);
        w.setBlock(MINER.below(5).east(2), Blocks.DIAMOND_ORE.defaultBlockState(), 3);
        miner = (TileEntityDigitalMiner)w.getBlockEntity(MINER);
        miner.getSecurity().setOwnerUUID(A);
        // Force the 4-5 redstone from one ore across at least two actual insertions.
        miner.getInventorySlots(null).get(0).setStack(new ItemStack(Items.REDSTONE, 63));
        w.setBlock(MINER.below(5).west(2), Blocks.REDSTONE_ORE.defaultBlockState(), 3);
        miner.setRadiusFromPacket(3);
        miner.setMaxYFromPacket(95);
        miner.setMinYFromPacket(95);
        if (!miner.getInverse()) miner.toggleInverse();
        Bindings links = Bindings.of(w.getServer());
        check(links.add(A, miner) && links.add(A, input) && links.add(A, output) && links.add(A, tube)
                && links.add(A, w.getBlockEntity(PIPE.east())), "link");
    }
    private static void restore(ServerWorld w, ServerQuestFile f) {
        qio = f.getTask(0x762003);
        transport = f.getTask(0x762004);
        mined = f.getTask(0x762005);
        check(qio != null && transport != null && mined != null, "definitions after restart");
        array = (TileEntityQIODriveArray)w.getBlockEntity(DRIVE);
        miner = (TileEntityDigitalMiner)w.getBlockEntity(MINER);
        TileEntityQIOImporter input = (TileEntityQIOImporter)w.getBlockEntity(IN);
        TileEntityQIOExporter output = (TileEntityQIOExporter)w.getBlockEntity(OUT);
        from = (BarrelTileEntity)w.getBlockEntity(IN.relative(input.getDirection().getOpposite()));
        to = (BarrelTileEntity)w.getBlockEntity(OUT.relative(output.getDirection().getOpposite()));
        source = (BarrelTileEntity)w.getBlockEntity(PIPE.west());
        target = (BarrelTileEntity)w.getBlockEntity(PIPE.east(2));
        check(count(to, Items.DIRT) == 27 * 64 && count(target, Items.DIRT) == 27 * 64,
                "blocked receivers did not survive");
        check(count(source, Items.IRON_INGOT) == 6 && f.getData(A).getProgress(qio) == 12
                && f.getData(A).getProgress(mined) == 1, "ledger or pending stack changed");
        System.out.println("Q16_RESTORED blocked=2 pending=6 QIO=12 diamonds=1");
    }

    private static int count(BarrelTileEntity b, Item item) {
        int n = 0;
        for (int i=0; i<b.getContainerSize(); i++) if (b.getItem(i).getItem() == item) n += b.getItem(i).getCount();
        return n;
    }

    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event) {
        if (System.getProperty("q16.energy") != null || Boolean.getBoolean("q16.networks")
                || Boolean.getBoolean("q16.ore") || Boolean.getBoolean("q16.lines")
                || done || event.phase != TickEvent.Phase.END
                || (time == 0 && !Files.isRegularFile(Paths.get("disposable-only")))) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        check(server.isDedicatedServer() && !server.usesAuthentication() && server.getPlayerCount() == 0, "offline fixture only");
        if (++time == 5) {
            server.overworld().setChunkForced(0, 0, true);
            server.overworld().setChunkForced(1, 0, true);
        }
        if (time < 40) return;
        ServerWorld w = server.overworld();
        ServerQuestFile f = ServerQuestFile.INSTANCE;
        TeamData owner = f.getData(A), rival = f.getData(B);
        if (time == 40) {
            if (RESTORED) restore(w, f);
            else build(w, f);
        }
        if (ModList.get().isLoaded("mekanismgenerators")) GeneratorCheck.tick(w, time, owner, rival);
        if (time < 80) return;
        QIOFrequency freq = array.getQIOFrequency();
        check(freq != null && freq.getTotalItemCountCapacity() > 0, "drive missing");
        miner.getEnergyContainer().setEnergy(miner.getEnergyContainer().getMaxEnergy());
        if (time == 80 && !RESTORED) {
            miner.start();
            ResourceLocation metric = new ResourceLocation("questweft_mekanism:qio_stock");
            check(Metrics.identity(metric, array) == freq && Metrics.identity(metric, w.getBlockEntity(IN)) == freq, "QIO identity");
            from.setItem(0, new ItemStack(Items.BREAD, 12));
            source.setItem(0, new ItemStack(Items.IRON_INGOT, 6));
        }
        int diamonds = miner.getInventorySlots(null).stream().filter(s -> s.getStack().getItem() == Items.DIAMOND)
                .mapToInt(s -> s.getCount()).sum();
        check(owner.getProgress(mined) == diamonds && rival.getProgress(mined) == 0, "miner output mismatch");
        int redstone = miner.getInventorySlots(null).stream().filter(s -> s.getStack().getItem() == Items.REDSTONE)
                .mapToInt(s -> s.getCount()).sum() - 63;
        check(owner.getProgress(f.getTask(0x762006)) == redstone && rival.getProgress(f.getTask(0x762006)) == 0,
                "split redstone total");
        long dependent = owner.getProgress(f.getTask(0x76200A));
        check(dependent == (firstDrop == 0 ? 0 : redstone - firstDrop), "sibling slot unlocked dependent");
        check(rival.getProgress(f.getTask(0x762008)) + rival.getProgress(f.getTask(0x76200A)) == 0, "miner rival");
        long imported = 12 - count(from, Items.BREAD);
        long exported = count(to, Items.BREAD);
        int sent = count(target, Items.IRON_INGOT);
        long qc = owner.getProgress(qio), tc = owner.getProgress(transport);
        if (time % 40 == 0) System.out.println("Q16_TICK " + time + " input=" + imported + " output=" + exported
                + " stored=" + freq.getTotalItemCount() + " credited=" + qc + " delivered=" + sent + " credited=" + tc + " diamonds=" + diamonds + " toMine=" + miner.getToMine());
        check(imported == freq.getTotalItemCount() + exported && qc == imported + exported, "QIO mismatch " + imported + "/" + exported + "/" + qc);
        if (ModList.get().isLoaded("mekanismgenerators") && time>200) {
            int pending=count(source,Items.IRON_INGOT);
            if (!rejected && pending<6) {
                for (int i=0;i<target.getContainerSize();i++) target.setItem(i,new ItemStack(Items.DIRT,64));
                rejected=true;
                System.out.println("Q16_REJECT source="+pending+" sent="+sent+" credit="+tc);
            } else if (rejected && !returned && pending==6) {
                check(tc==0,"HOME credit");
                returned=true;
                System.out.println("Q16_HOME tick="+time+" restored="+pending+" sent="+sent+" credit="+tc);
                alternate=barrel(w,PIPE.east().south(),false);
            } else if (returned && !redirected && pending<6) {
                for (int i=0;i<alternate.getContainerSize();i++) alternate.setItem(i,new ItemStack(Items.DIRT,64));
                target.clearContent();
                redirected=true;
                System.out.println("Q16_REROUTE tick="+time+" pending="+pending+" sent="+sent+" credit="+tc);
            }
            if (time==520) check(redirected && sent==6 && tc==6,"reroute");
        }
        check(tc == sent, "transport mismatch " + sent + "/" + tc);
        check(rival.getProgress(qio) + rival.getProgress(transport) == 0, "rival");
        if (time == 200) {
            check(redstone >= 4 && redstone <= 5 && miner.getInventorySlots(null).get(0).getCount() == 64
                    && owner.isCompleted(f.getTask(0x762008)), "split insertion");
            System.out.println("Q16_SPLIT redstone=" + redstone + " firstSlot=64 open=" + owner.getProgress(f.getTask(0x762006))
                    + " prerequisite=1 dependent=0 rival=0");
            check(imported == 12 && exported == 0 && tc == 0, "blocked");
            if (Boolean.getBoolean("q16.checkpoint")) {
                check(diamonds == 1 && count(source, Items.IRON_INGOT) == 6, "unexpected outstanding work");
                f.saveNow();
                server.saveAllChunks(true, true, true);
                System.out.println("Q16_SAVED blocked=2 pending=6 QIO=12 diamonds=1");
                done = true;
                server.halt(false);
                return;
            }
            firstDrop = redstone;
            miner.stop();
            miner.reset();
            w.setBlock(MINER.below(5).west(2), Blocks.REDSTONE_ORE.defaultBlockState(), 3);
            miner.start();
            to.clearContent();
            target.clearContent();
        }
        if ((!ModList.get().isLoaded("mekanismgenerators") || time>=520) && diamonds == 1 && sent == 6 && exported == 12 && dependent >= 4 && ++finished > 35) {
            check(dependent <= 5, "multiple redstone drops on second operation");
            System.out.println("Q16_SECOND redstone=" + redstone + " open=" + owner.getProgress(f.getTask(0x762006))
                    + " prerequisite=1 dependent=" + dependent + " rival=0");
            System.out.println("Q16_PASS grossQio=" + qc + " transported=" + tc + " mined=1 rival=0");
            for (long id = 0x763210; id < 0x763213; id++) {
                Task example = f.getTask(id);
                check(example != null && owner.isCompleted(example) && !rival.isCompleted(example), "example " + id);
                System.out.println("Q16_EXAMPLE " + example.getCodeString() + " " + example.getType().id
                        + " progress=" + owner.getProgress(example) + "/" + example.getMaxProgress() + " rival=0");
            }
            done = true;
            server.halt(false);
        }
        check(time < 700, "timeout");
    }
}
