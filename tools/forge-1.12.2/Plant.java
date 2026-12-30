package dev.nstut.questweft;

import com.feed_the_beast.ftblib.lib.data.*;
import com.feed_the_beast.ftbquests.quest.Chapter;
import com.feed_the_beast.ftbquests.quest.Quest;
import com.feed_the_beast.ftbquests.quest.ServerQuestFile;
import com.feed_the_beast.ftbquests.quest.task.Task;
import com.feed_the_beast.ftbquests.quest.task.TaskType;
import dev.nstut.questweft.api.Metrics;
import mekanism.api.energy.IStrictEnergyStorage;
import mekanism.api.gas.*;
import mekanism.common.MekanismBlocks;
import mekanism.common.recipe.RecipeHandler;
import mekanism.common.tile.TileEntityInductionCasing;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

@Mod(modid="weftplant", name="Plant fixture", version="0.0.1", serverSideOnly=true, dependencies="required-after:questweft_mekanism")
@Mod.EventBusSubscriber(modid="weftplant")
public final class Plant {
    private static final BlockPos ORIGIN = new BlockPos(2049,80,2049);
    private static final short TEAM = 41, RIVAL = 42;
    private static final int BASE = 0x751003;
    private static Quest quest;
    private static int ticks;
    private static TileEntityInductionCasing a, b;
    private static TileEntity saw;
    private static TileEntity oxidizer;

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static void task(String type, String output) {
        Task task = TaskType.createTask(quest, type);
        task.id = BASE + quest.tasks.size();
        NBTTagCompound data = new NBTTagCompound();
        data.setString("scope", "LINKED");
        data.setLong("count", 1000);
        data.setString("output", output);
        task.readData(data);
        quest.tasks.add(task);
    }

    private static Quest stage(Chapter chapter, int index, String type, String output, int target, Quest prerequisite) {
        Quest stage = new Quest(chapter);
        stage.id = BASE + 100 + index;
        if (prerequisite != null) stage.dependencies.add(prerequisite);
        chapter.quests.add(stage);
        Task task = TaskType.createTask(stage, type);
        task.id = BASE + index;
        NBTTagCompound config = new NBTTagCompound();
        config.setString("scope", "LINKED");
        config.setLong("count", target);
        config.setString("output", output);
        task.readData(config);
        stage.tasks.add(task);
        return stage;
    }

    private static long progress(short team, int index) {
        ServerQuestFile file = ServerQuestFile.INSTANCE;
        return file.getData(team).getTaskData(file.getTask(BASE + index)).progress;
    }

    private static long probe(String id, TileEntity tile, String filter) throws Exception {
        Task metric = TaskType.createTask(quest, "questweft_mekanism:" + id);
        java.lang.reflect.Field field = MeasurementTask.class.getDeclaredField("probe");
        field.setAccessible(true);
        return ((Metrics.Probe) field.get(metric)).read(tile, filter);
    }

    private static void setup(MinecraftServer server, WorldServer world) {
        ServerQuestFile file = ServerQuestFile.INSTANCE;
        check(file.chapters.size() == 1, "sample chapter");
        for (int i = 0; i < 3; i++) check(file.getTask(0x00d11203 + i) != null, "missing sample task " + i);
        System.out.println("PARITY sample chapter loaded with three tasks");
        Chapter chapter = new Chapter(file);
        chapter.id = BASE - 2;
        quest = new Quest(chapter);
        quest.id = BASE - 1;
        task("questweft_mekanism:machine_processing", "minecraft:stick");
        task("questweft:item_production", "minecraft:stick");
        task("questweft:item_production", "minecraft:apple");
        task("questweft_mekanism:chemical_production", "oxygen");
        task("questweft_mekanism:chemical_production", "hydrogen");
        task("questweft:item_production", "");
        file.chapters.add(chapter);
        chapter.quests.add(quest);
        Quest machine = stage(chapter, 6, "questweft_mekanism:machine_processing", "minecraft:stick", 1, null);
        Quest primary = stage(chapter, 7, "questweft:item_production", "minecraft:stick", 3, null);
        stage(chapter, 8, "questweft:item_production", "minecraft:apple", 1000, machine);
        stage(chapter, 9, "questweft:item_production", "minecraft:apple", 1000, primary);
        for (int i=10;i<=13;i++) {
            String type = "questweft_mekanism:chemical_" + (i<12 ? "production" : "consumption");
            ProcessingTask gas = (ProcessingTask)stage(chapter,i,type,"oxygen",1000,null).tasks.get(0);
            NBTTagCompound tag = new NBTTagCompound();
            gas.writeData(tag);
            if (i==10 || i==12) tag.setString("recipe", "minecraft:stick");
            if (i==11 || i==13) tag.setString("input","minecraft:clay_ball");
            gas.readData(tag);
            String error=gas.problem();
            System.out.println("PARITY gas filter "+i+" validation="+(error.isEmpty() ? "OK" : error));
            check(i==11 ? error.isEmpty() : error.equals(i==13 ? "Clear unsupported input filter" : "Clear unsupported recipe filter"),"gas filter "+i);
        }
        file.refreshIDMap();
        for (short id : new short[]{TEAM, RIVAL}) {
            Universe u = Universe.get();
            ForgeTeam team = new ForgeTeam(u, id, "plant" + id, TeamType.SERVER);
            u.addTeam(team);
            team.markDirty();
            for (Quest stage : chapter.quests) for (Task t : stage.tasks) file.getData(id).createTaskData(t);
            check(!file.getTask(BASE+8).quest.canStartTasks(file.getData(id))
                    && !file.getTask(BASE+9).quest.canStartTasks(file.getData(id)), "both gates start locked");
        }
        check(dev.nstut.questweft.api.Objective.get("questweft_mekanism:gas_stored").options().containsKey("oxygen"), "gas choices");
        world.getChunk(ORIGIN);
        for (int x=0; x<4; x++) for (int y=0; y<3; y++) for (int z=0; z<3; z++) {
            int meta = y == 1 && x == 1 && z != 1 ? 2 : 1;
            if (y == 1 && z == 1 && x > 0 && x < 3) meta = x + 2;
            world.setBlockState(ORIGIN.add(x,y,z), MekanismBlocks.BasicBlock2.getStateFromMeta(meta));
        }
        a = (TileEntityInductionCasing)world.getTileEntity(ORIGIN.add(1,1,0));
        b = (TileEntityInductionCasing)world.getTileEntity(ORIGIN.add(1,1,2));
        RecipeHandler.addPrecisionSawmillRecipe(new ItemStack(Items.BRICK), new ItemStack(Items.STICK, 3),
                new ItemStack(Items.APPLE, 2), 1.0);
        RecipeHandler.addChemicalOxidizerRecipe(new ItemStack(Items.CLAY_BALL), new GasStack(GasRegistry.getGas("oxygen"), 125));
        world.setBlockState(ORIGIN.east(6), MekanismBlocks.MachineBlock2.getStateFromMeta(5));
        world.setBlockState(ORIGIN.east(8), MekanismBlocks.MachineBlock2.getStateFromMeta(1));
        saw = world.getTileEntity(ORIGIN.east(6));
        oxidizer = world.getTileEntity(ORIGIN.east(8));
        ((IInventory)saw).setInventorySlotContents(0, new ItemStack(Items.BRICK));
        ((IInventory)saw).setInventorySlotContents(4, new ItemStack(Items.APPLE, 64));
        ((IInventory)oxidizer).setInventorySlotContents(0, new ItemStack(Items.CLAY_BALL));
        check(Bindings.of(server).bind(TEAM, saw, true) && Bindings.of(server).bind(TEAM, oxidizer, false), "links");
    }

    private static int accepted;
    private static long grossTicks;
    private static final BlockPos START = ORIGIN.south(10).east(12);
    private static void transport(WorldServer world) throws Exception {
        if (ticks == 0) {
            world.setBlockState(START, net.minecraft.init.Blocks.CHEST.getDefaultState());
            world.setBlockState(START.east(4), net.minecraft.init.Blocks.CHEST.getDefaultState());
            for (int i = 1; i <= 3; i++) {
                world.setBlockState(START.east(i), MekanismBlocks.Transmitter.getStateFromMeta(3));
            }
            IInventory source = (IInventory)world.getTileEntity(START);
            source.setInventorySlotContents(0, new ItemStack(Items.DIAMOND, 7));
            IInventory target = (IInventory)world.getTileEntity(START.east(4));
            for (int i = 0; i < 27; i++) target.setInventorySlotContents(i,new ItemStack(Items.BRICK,64));
        }
        TileEntity end = world.getTileEntity(START.east(3));
        mekanism.common.tile.transmitter.TileEntitySidedPipe first =
                (mekanism.common.tile.transmitter.TileEntitySidedPipe) world.getTileEntity(START.east());
        if (ticks == 10) {
            first.connectionTypes[net.minecraft.util.EnumFacing.WEST.ordinal()] =
                    mekanism.common.tile.transmitter.TileEntitySidedPipe.ConnectionType.PULL;
            first.refreshConnections();
        }
        if (ticks < 20) return;
        long nodes = probe("transporter_nodes",end,"");
        long flow = probe("transporter_insertions",end,"");
        IInventory target = (IInventory)world.getTileEntity(START.east(4));
        ItemStack delivered = target.getStackInSlot(0);
        int current = delivered.getItem() == Items.DIAMOND ? delivered.getCount() : 0;
        if (ticks % 25 == 0 || current != accepted)
            System.out.println("PARITY transport tick="+ticks+" nodes="+nodes+" items="+current+" flow="+flow);
        if (ticks < 350) {
            check(nodes == 3 && flow >= 0 && probe("transporter_insertions",first,"") == flow,"network view");
            grossTicks += flow;
        }
        if (ticks == 60) {
            check(grossTicks == 0 && current == 0, "blocked transfer");
            target.setInventorySlotContents(0, ItemStack.EMPTY);
        }
        if (ticks == 350) {
            check(current == 7 && grossTicks == 140 && flow == 0, "transport ledger "+grossTicks);
            world.setBlockToAir(START.east(2));
        }
        if (ticks == 390) {
            check(nodes == 1 && flow == 0, "split");
            world.setBlockState(START.east(2), MekanismBlocks.Transmitter.getStateFromMeta(3));
        }
        if (ticks == 440) check(nodes==3 && flow==0,"merge");
        accepted=current;
    }

    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e) throws Exception {
        if (e.phase != TickEvent.Phase.END || ticks > 550) return;
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        WorldServer world = server.getWorld(0);
        if (ticks == 0) setup(server, world);
        transport(world);
        // WorldServer suspends tile updates after 300 ticks without players.
        world.resetUpdateEntityTick();
        check(world.isBlockLoaded(ORIGIN, false) && !saw.isInvalid(), "fixture chunk unloaded");
        ((IStrictEnergyStorage)saw).setEnergy(100000);
        ((IStrictEnergyStorage)oxidizer).setEnergy(100000);
        if (ticks == 22) {
            Object token = new Object();
            String key = "questweft_mekanism:chemical_production";
            dev.nstut.questweft.api.Processing.record(oxidizer, key, token, null, ItemStack.EMPTY, new ItemStack(Items.BRICK));
            check(progress(TEAM,3)==0, "generic quantity");
        }
        if (ticks == 30) {
            check(a.structure != null && a.structure == b.structure, "ports");
            a.setEnergy(5120);
            ((IInventory)saw).setInventorySlotContents(4, new ItemStack(Items.APPLE, 5));
        }
        if (ticks == 60 || ticks == 100 || ticks == 160) {
            long energy = probe("matrix_energy", b, "");
            System.out.println("PARITY tick=" + ticks + " joules=" + energy + " cells=" + probe("matrix_cells", a, "")
                    + " providers=" + probe("matrix_providers", a, "") + " capacity=" + probe("matrix_capacity", a, "")
                    + " fe=" + probe("matrix_capacity_fe", a, ""));
            check(energy == (ticks == 100 ? -1 : 5120), "matrix energy");
            if (ticks == 60) world.setBlockToAir(ORIGIN);
            if (ticks == 100) world.setBlockState(ORIGIN, MekanismBlocks.BasicBlock2.getStateFromMeta(1));
        }
        for (int i=0; i<10; i++) check(progress(RIVAL,i) == 0, "rival");
        if (ticks % 50 == 0) {
            System.out.println("PARITY tick=" + ticks + " saw=" + progress(TEAM,0) + " sticks=" + progress(TEAM,1)
                    + " apples=" + progress(TEAM,2) + " oxygen=" + progress(TEAM,3)
                    + " gas=" + probe("gas_stored", oxidizer, "oxygen") + " hydrogen=" + progress(TEAM,4)
                    + " wildcard=" + progress(TEAM,5) + " machineGate=" + progress(TEAM,6)
                    + " stickGate=" + progress(TEAM,7) + " afterMachine=" + progress(TEAM,8)
                    + " afterStick=" + progress(TEAM,9)
                    + " physical=" + ((IInventory)saw).getStackInSlot(2) + "/" + ((IInventory)saw).getStackInSlot(4));
        }
        if (ticks == 300) {
            check(progress(TEAM,0)==1 && progress(TEAM,1)==3 && progress(TEAM,2)==2, "saw");
            check(((IInventory)saw).getStackInSlot(2).getCount()==3 && ((IInventory)saw).getStackInSlot(4).getCount()==7, "slots");
            check(progress(TEAM,3)==125 && progress(TEAM,4)==0 && probe("gas_stored",oxidizer,"oxygen")==125, "gas");
            check(progress(TEAM,5)==5 && progress(TEAM,6)==1 && progress(TEAM,7)==3, "open goals");
            check(progress(TEAM,8)==0 && progress(TEAM,9)==0, "byproduct leaked into newly opened tasks");
            ServerQuestFile file = ServerQuestFile.INSTANCE;
            check(file.getTask(BASE+8).quest.canStartTasks(file.getData(TEAM))
                    && file.getTask(BASE+9).quest.canStartTasks(file.getData(TEAM)), "gates did not open");
            ((IInventory)saw).setInventorySlotContents(0, new ItemStack(Items.BRICK));
        }
        if (ticks == 550) {
            check(progress(TEAM,10)==0 && progress(TEAM,11)==125 && progress(TEAM,12)==0 && progress(TEAM,13)==0, "filter credit");
            System.out.println("PARITY staleFilters=0 oxideInput=125");
            check(progress(TEAM,0)==2 && progress(TEAM,1)==6 && progress(TEAM,2)==4 && progress(TEAM,5)==10, "open goals after two");
            check(progress(TEAM,8)==2 && progress(TEAM,9)==2, "second operation unlock");
            check(((IInventory)saw).getStackInSlot(2).getCount()==6 && ((IInventory)saw).getStackInSlot(4).getCount()==9, "final slots");
            System.out.println("PARITY PASS generators=" + net.minecraftforge.fml.common.Loader.isModLoaded("mekanismgenerators"));
            server.initiateShutdown();
        }
        ticks++;
    }
}
