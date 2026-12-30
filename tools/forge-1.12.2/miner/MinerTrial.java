package dev.nstut.questweft;

import com.feed_the_beast.ftblib.lib.data.*;
import com.feed_the_beast.ftbquests.quest.Chapter;
import com.feed_the_beast.ftbquests.quest.Quest;
import com.feed_the_beast.ftbquests.quest.ServerQuestFile;
import com.feed_the_beast.ftbquests.quest.task.Task;
import com.feed_the_beast.ftbquests.quest.task.TaskType;
import java.io.File;
import mekanism.common.MekanismBlocks;
import mekanism.common.tile.TileEntityDigitalMiner;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.IInventory;
import mekanism.api.energy.IStrictEnergyStorage;
import mekanism.common.base.IActiveState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

@Mod(modid="weftminer", name="Miner trial", version="0.0.1", serverSideOnly=true, dependencies="required-after:questweft_mekanism")
@Mod.EventBusSubscriber(modid="weftminer")
public final class MinerTrial {
    private static final BlockPos POS = new BlockPos(2056, 80, 2056);
    private static final BlockPos SOURCE = POS.down(10);
    private static final short TEAM = 41, RIVAL = 42;
    private static final int BASE = 0x751003;
    private static int tick, release, first;
    private static TileEntityDigitalMiner miner;
    private static IInventory inventory;
    private static IStrictEnergyStorage power;
    private static IActiveState active;

    private static void check(boolean ok, String reason) { if (!ok) throw new AssertionError(reason); }

    private static Quest stage(Chapter chapter, int index, String output, int amount, Quest prerequisite) {
        Quest stage = new Quest(chapter);
        stage.id = BASE + 100 + index;
        if (prerequisite != null) stage.dependencies.add(prerequisite);
        chapter.quests.add(stage);
        Task task = TaskType.createTask(stage, "questweft_mekanism:miner_output");
        task.id = BASE + index;
        NBTTagCompound config = new NBTTagCompound();
        config.setString("scope", "LINKED");
        config.setLong("count", amount);
        config.setString("output", output);
        task.readData(config);
        stage.tasks.add(task);
        return stage;
    }

    private static long progress(short team, int index) {
        ServerQuestFile file = ServerQuestFile.INSTANCE;
        return file.getData(team).getTaskData(file.getTask(BASE + index)).progress;
    }

    private static void setup(MinecraftServer server, WorldServer world) throws Exception {
        ServerQuestFile file = ServerQuestFile.INSTANCE;
        Chapter chapter = new Chapter(file);
        chapter.id = BASE - 2;
        file.chapters.add(chapter);
        Quest gate = stage(chapter, 0, "minecraft:redstone", 1, null);
        stage(chapter, 1, "minecraft:redstone", 50, null);
        stage(chapter, 2, "minecraft:redstone", 50, gate);
        stage(chapter, 3, "minecraft:diamond", 50, null);
        file.refreshIDMap();
        for (short id : new short[]{TEAM, RIVAL}) {
            Universe u = Universe.get();
            ForgeTeam team = new ForgeTeam(u, id, "miner" + id, TeamType.SERVER);
            u.addTeam(team);
            team.markDirty();
            for (Quest stage : chapter.quests) for (Task t : stage.tasks) file.getData(id).createTaskData(t);
        }
        check(!file.getTask(BASE + 2).quest.canStartTasks(file.getData(TEAM)), "gate");
        world.getChunk(POS);
        world.setBlockState(SOURCE, Blocks.REDSTONE_ORE.getDefaultState());
        world.setBlockState(SOURCE.east(), Blocks.REDSTONE_ORE.getDefaultState());
        for (int meta = 0; meta < 16; meta++) {
            IBlockState state = MekanismBlocks.MachineBlock.getStateFromMeta(meta);
            if (state.getBlock().createTileEntity(world, state) instanceof TileEntityDigitalMiner) {
                world.setBlockState(POS, state);
                break;
            }
        }
        miner = (TileEntityDigitalMiner)world.getTileEntity(POS);
        TileEntity tile = world.getTileEntity(POS);
        check(tile != null && Bindings.of(server).bind(TEAM, tile, true), "miner binding");
        inventory = (IInventory)tile;
        power = (IStrictEnergyStorage)tile;
        active = (IActiveState)tile;
        TileEntityDigitalMiner.class.getMethod("setRadius", int.class).invoke(miner, 2);
        miner.minY = 70;
        miner.maxY = 71;
        miner.inverse = true;
        miner.doEject = false;
        for (int i = 0; i < 27; i++) inventory.setInventorySlotContents(i, new ItemStack(Items.BRICK, 64));
        power.setEnergy(power.getMaxEnergy());
    }

    @SubscribeEvent public static void run(TickEvent.ServerTickEvent e) throws Exception {
        if (e.phase != TickEvent.Phase.END || !new File("miner-test").isFile()) return;
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        WorldServer world = server.getWorld(0);
        check(server.isDedicatedServer() && !server.isServerInOnlineMode(), "offline");
        if (++tick == 1) setup(server, world);
        if (tick == 5) TileEntityDigitalMiner.class.getMethod("start").invoke(miner);
        check(tick < 500, "miner timeout");
        power.setEnergy(power.getMaxEnergy());
        miner.delay = 0;
        if (tick < 6) return;
        int remaining = (world.isAirBlock(SOURCE) ? 0 : 1) + (world.isAirBlock(SOURCE.east()) ? 0 : 1);
        int stored = 0;
        for (int i = 0; i < 27; i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (stack.getItem() == Items.REDSTONE) stored += stack.getCount();
        }
        for (int i = 0; i < 4; i++) check(progress(RIVAL, i) == 0, "rival");
        check(progress(TEAM, 3) == 0, "wrong output");
        if (tick % 20 == 0 || remaining < 2)
            System.out.println("MINER tick=" + tick + " state=" + miner.searcher.state + " active=" + active.getActive()
                    + " ores=" + remaining + " dust=" + stored + " open=" + progress(TEAM,1) + " gated=" + progress(TEAM,2));
        if (release == 0) {
            check(remaining == 2 && progress(TEAM, 1) == 0 && stored == 0, "full inventory");
            if (tick >= 20 && active.getActive()) {
                release = tick;
                inventory.setInventorySlotContents(0, new ItemStack(Items.REDSTONE, 7));
            }
            return;
        }
        check(progress(TEAM, 1) == stored - 7, "credit only new dust");
        if (remaining == 1 && first == 0) {
            first = stored - 7;
            check(first >= 4 && first <= 5 && progress(TEAM, 0) == 1 && progress(TEAM, 2) == 0, "first commit");
        }
        if (remaining == 0) {
            int second = stored - 7 - first;
            check(first > 0 && second >= 4 && second <= 5 && progress(TEAM, 2) == second, "second commit");
            System.out.println("MINER PASS first=" + first + " second=" + second + " rival=0 wrongFilter=0");
            server.initiateShutdown();
        }
    }
}
