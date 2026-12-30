package dev.nstut.questweft;

import com.feed_the_beast.ftblib.lib.data.*;
import com.feed_the_beast.ftbquests.quest.Chapter;
import com.feed_the_beast.ftbquests.quest.Quest;
import com.feed_the_beast.ftbquests.quest.ServerQuestFile;
import com.feed_the_beast.ftbquests.quest.task.Task;
import com.feed_the_beast.ftbquests.quest.task.TaskType;
import java.io.File;
import mekanism.common.MekanismBlocks;
import mekanism.common.tile.*;
import mekanism.generators.common.GeneratorsBlocks;
import mekanism.generators.common.tile.TileEntityBioGenerator;
import mekanism.common.config.MekanismConfig;
import mekanism.common.config.GeneralConfig;
import dev.nstut.questweft.api.Metrics;
import mekanism.common.recipe.RecipeHandler;
import mekanism.api.infuse.*;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.inventory.IInventory;
import mekanism.api.energy.IStrictEnergyStorage;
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

@Mod(modid="weftpower", name="Power trial", version="0.0.1", serverSideOnly=true, dependencies="required-after:questweft_mekanism")
@Mod.EventBusSubscriber(modid="weftpower")
public final class PowerTrial {
    private static final BlockPos POS = new BlockPos(2056, 80, 2056);
    private static final short TEAM = 41, RIVAL = 42;
    private static final int BASE = 0x751003;
    private static int tick;
    private static TileEntity infuser, generator;
    private static double lastJ, lastSupply;
    private static long consumed, generated;
    private static boolean disabled;
    private static boolean done;
    private static void check(boolean ok, String reason) { if (!ok) throw new AssertionError(reason); }

    private static Quest stage(Chapter chapter, int index, String type, String output, int amount, Quest prerequisite) {
        Quest stage = new Quest(chapter);
        stage.id = BASE + 100 + index;
        if (prerequisite != null) stage.dependencies.add(prerequisite);
        chapter.quests.add(stage);
        Task task = TaskType.createTask(stage, type);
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
        GeneralConfig config = MekanismConfig.current().general;
        disabled = Boolean.getBoolean("disabled");
        System.out.println("POWER blacklist=" + config.blacklistForge.val() + " J_to_FE=" + config.TO_FORGE.val()
                + " FE_to_J=" + config.FROM_FORGE.val() + " J_to_RF=" + config.TO_RF.val());
        check(config.blacklistForge.val() == disabled && config.TO_FORGE.val() == 0.25
                && config.FROM_FORGE.val() == 4 && config.TO_RF.val() != 0.25, "conversion");
        InfuseType carbon = InfuseRegistry.getInfuseMap().values().stream()
                .filter(t -> t.name.equalsIgnoreCase("carbon")).findFirst().get();
        stage(chapter, 0, "questweft:energy_consumption", "", 100000, null);
        stage(chapter, 1, "questweft:energy_generation", "", 100000, null);
        Quest gate = stage(chapter, 2, "questweft_mekanism:infusion_consumption", carbon.name, 6, null);
        stage(chapter, 3, "questweft:energy_consumption", "", 100000, gate);
        file.refreshIDMap();
        for (short id : new short[]{TEAM, RIVAL}) {
            Universe u = Universe.get();
            ForgeTeam team = new ForgeTeam(u, id, "power" + id, TeamType.SERVER);
            u.addTeam(team);
            team.markDirty();
            for (Quest stage : chapter.quests) for (Task t : stage.tasks) file.getData(id).createTaskData(t);
        }
        RecipeHandler.addMetallurgicInfuserRecipe(carbon, 6, new ItemStack(Items.CLAY_BALL), new ItemStack(Items.APPLE));
        world.getChunk(POS);
        infuser = install(server, world, TileEntityMetallurgicInfuser.class, MekanismBlocks.MachineBlock, 0);
        generator = install(server, world, TileEntityBioGenerator.class, GeneratorsBlocks.Generator, 2);
        ((TileEntityMetallurgicInfuser)infuser).infuseStored.setType(carbon).setAmount(10);
        ((IInventory)infuser).setInventorySlotContents(2, new ItemStack(Items.CLAY_BALL));
        ((TileEntityBioGenerator)generator).bioFuelSlot.setFluid(1000);
        IStrictEnergyStorage out = (IStrictEnergyStorage)generator;
        out.setEnergy(out.getMaxEnergy() - 12);
        lastSupply = out.getEnergy();
        IStrictEnergyStorage in = (IStrictEnergyStorage)infuser;
        in.setEnergy(in.getMaxEnergy());
        lastJ = in.getEnergy();
    }

    private static TileEntity install(MinecraftServer server, WorldServer world, Class<?> type, Block block, int offset) {
        for (int meta = block == GeneratorsBlocks.Generator ? 4 : 0; meta < 16; meta++) {
            IBlockState state = block.getStateFromMeta(meta);
            if (!type.isInstance(block.createTileEntity(world, state))) continue;
            world.setBlockState(POS.east(offset), state);
            TileEntity tile = world.getTileEntity(POS.east(offset));
            check(Bindings.of(server).bind(TEAM, tile, offset == 0), "link");
            return tile;
        }
        throw new AssertionError(type);
    }

    static long joules(TileEntity tile) throws Exception {
        Quest quest = ServerQuestFile.INSTANCE.getTask(BASE).quest;
        Task metric = TaskType.createTask(quest, "questweft_mekanism:energy_joules");
        java.lang.reflect.Field field = MeasurementTask.class.getDeclaredField("probe");
        field.setAccessible(true);
        return ((Metrics.Probe)field.get(metric)).read(tile, "");
    }

    @SubscribeEvent public static void run(TickEvent.ServerTickEvent e) throws Exception {
        if (e.phase != TickEvent.Phase.END || !new File("power-test").isFile() || done) return;
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        WorldServer world = server.getWorld(0);
        check(server.isDedicatedServer() && !server.isServerInOnlineMode(), "offline");
        if (++tick == 1) {
            setup(server, world);
            return;
        }
        IStrictEnergyStorage in = (IStrictEnergyStorage)infuser, out = (IStrictEnergyStorage)generator;
        double cost = lastJ - in.getEnergy(), gain = out.getEnergy() - lastSupply;
        check(cost >= 0 && gain >= 0, "wrong sign");
        if (!disabled) {
            consumed += (long)(cost * 0.25);
            generated += (long)(gain * 0.25);
        }
        if (tick < 5 || tick % 50 == 0 || progress(TEAM,2) == 6)
            System.out.println("POWER tick=" + tick + " deltaJ=" + cost + "," + gain
                    + " J=" + joules(infuser) + "," + joules(generator)
                    + " cumulativeFE=" + progress(TEAM, 0) + "," + progress(TEAM, 1) + " gated=" + progress(TEAM, 3));
        check(joules(infuser) == (long)in.getEnergy() && joules(generator) == (long)out.getEnergy(), "stored joules");
        check(progress(TEAM, 0) == consumed && progress(TEAM, 1) == generated, "FE delta");
        for (int i = 0; i < 4; i++) check(progress(RIVAL, i) == 0, "rival");
        if (tick == 2) check(gain == 12, "capped generation");
        if (tick == 3) {
            check(gain == 0, "full generator");
            out.setEnergy(0);
        }
        if (tick == 4) check(gain > 12, "normal generation");
        // Direct test setup writes are outside the real machine arithmetic.
        in.setEnergy(in.getMaxEnergy());
        lastJ = in.getEnergy();
        lastSupply = out.getEnergy();
        if (progress(TEAM, 2) == 6) {
            check(progress(TEAM, 3) == 0, "same step crossed gate");
            check(disabled ? consumed == 0 && generated == 0 : consumed > 0 && generated > 0, "enabled");
            System.out.println("POWER PASS disabled=" + disabled + " generated=" + generated + " consumed=" + consumed);
            done = true;
            server.initiateShutdown();
        }
        check(tick < 300, "timeout");
    }
}
