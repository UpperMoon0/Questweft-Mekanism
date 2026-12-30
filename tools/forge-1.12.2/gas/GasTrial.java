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
import mekanism.common.tile.prefab.TileEntityAdvancedElectricMachine;
import mekanism.common.recipe.RecipeHandler;
import mekanism.api.gas.*;
import mekanism.api.infuse.*;
import net.minecraftforge.fluids.*;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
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

@Mod(modid="weftgas", name="Gas trial", version="0.0.1", serverSideOnly=true, dependencies="required-after:questweft_mekanism")
@Mod.EventBusSubscriber(modid="weftgas")
public final class GasTrial {
    private static final BlockPos POS = new BlockPos(2056, 80, 2056);
    private static final short TEAM = 41, RIVAL = 42;
    private static final int BASE = 0x751003;
    private static int tick, oxygenBefore, acidBefore, washed, total;
    private static TileEntity purifier, infuser, chamber, washer;
    private static Gas dirty, clean;
    private static void check(boolean ok, String reason) { if (!ok) throw new AssertionError(reason); }

    private static Quest stage(Chapter chapter, int index, String type, String output, int amount, Quest prerequisite) {
        Quest stage = new Quest(chapter);
        stage.id = BASE + 100 + index;
        if (prerequisite != null) stage.dependencies.add(prerequisite);
        chapter.quests.add(stage);
        Task task = TaskType.createTask(stage, "questweft_mekanism:" + type);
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
        for (Gas gas : GasRegistry.getRegisteredGasses()) {
            if (gas.getName().equalsIgnoreCase("iron")) dirty = gas;
            if (gas.getName().equalsIgnoreCase("cleaniron")) clean = gas;
        }
        System.out.println("GAS types " + GasRegistry.getRegisteredGasses() + " infusions " + InfuseRegistry.getInfuseMap().keySet());
        check(dirty != null && clean != null, "iron slurry");
        InfuseType carbon = InfuseRegistry.getInfuseMap().values().stream()
                .filter(t -> t.name.equalsIgnoreCase("carbon")).findFirst().get();
        stage(chapter, 0, "chemical_consumption", "oxygen", 5000, null);
        stage(chapter, 1, "infusion_consumption", carbon.name, 5000, null);
        stage(chapter, 2, "chemical_consumption", "sulfuricacid", 5000, null);
        stage(chapter, 3, "chemical_production", dirty.getName(), 5000, null);
        Quest spent = stage(chapter, 4, "chemical_consumption", dirty.getName(), 1, null);
        stage(chapter, 5, "chemical_production", clean.getName(), 5000, null);
        stage(chapter, 6, "chemical_production", clean.getName(), 5000, spent);
        stage(chapter, 7, "chemical_consumption", dirty.getName(), 5000, null);
        stage(chapter, 8, "chemical_production", "oxygen", 5000, null);
        file.refreshIDMap();
        for (short id : new short[]{TEAM, RIVAL}) {
            Universe u = Universe.get();
            ForgeTeam team = new ForgeTeam(u, id, "test" + id, TeamType.SERVER);
            u.addTeam(team);
            team.markDirty();
            for (Quest stage : chapter.quests) for (Task t : stage.tasks) {
                file.getData(id).createTaskData(t);
                String problem = ((ProcessingTask)t).problem();
                check(problem.isEmpty(), "config " + t.id + " " + problem);
            }
        }
        RecipeHandler.addPurificationChamberRecipe(new ItemStack(Items.BRICK), new ItemStack(Items.STICK));
        RecipeHandler.addMetallurgicInfuserRecipe(carbon, 6, new ItemStack(Items.CLAY_BALL), new ItemStack(Items.APPLE));
        world.getChunk(POS);
        purifier = install(server, world, TileEntityPurificationChamber.class, 0);
        infuser = install(server, world, TileEntityMetallurgicInfuser.class, 2);
        chamber = install(server, world, TileEntityChemicalDissolutionChamber.class, 4);
        washer = install(server, world, TileEntityChemicalWasher.class, 6);
        ((TileEntityAdvancedElectricMachine)purifier).gasTank.setGas(new GasStack(GasRegistry.getGas("oxygen"), 500));
        oxygenBefore = ((TileEntityAdvancedElectricMachine)purifier).gasTank.getStored();
        ((IInventory)purifier).setInventorySlotContents(0, new ItemStack(Items.BRICK));
        ((TileEntityMetallurgicInfuser)infuser).infuseStored.setType(carbon).setAmount(10);
        ((IInventory)infuser).setInventorySlotContents(2, new ItemStack(Items.CLAY_BALL));
        ((TileEntityChemicalDissolutionChamber)chamber).injectTank.setGas(new GasStack(GasRegistry.getGas("sulfuricacid"), 1000));
        acidBefore = ((TileEntityChemicalDissolutionChamber)chamber).injectTank.getStored();
        ((IInventory)chamber).setInventorySlotContents(1, new ItemStack(Blocks.IRON_ORE));
    }

    private static TileEntity install(MinecraftServer server, WorldServer world, Class<?> type, int offset) {
        for (Block block : new Block[]{MekanismBlocks.MachineBlock, MekanismBlocks.MachineBlock2, MekanismBlocks.MachineBlock3}) {
            for (int meta = 0; meta < 16; meta++) {
                IBlockState state = block.getStateFromMeta(meta);
                if (!type.isInstance(block.createTileEntity(world, state))) continue;
                world.setBlockState(POS.east(offset), state);
                TileEntity tile = world.getTileEntity(POS.east(offset));
                check(Bindings.of(server).bind(TEAM, tile, offset == 0), "bind " + type);
                return tile;
            }
        }
        throw new AssertionError(type);
    }

    @SubscribeEvent public static void run(TickEvent.ServerTickEvent e) throws Exception {
        if (e.phase != TickEvent.Phase.END || !new File("gas-test").isFile()) return;
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        WorldServer world = server.getWorld(0);
        check(server.isDedicatedServer() && !server.isServerInOnlineMode(), "offline");
        if (++tick == 1) setup(server, world);
        for (TileEntity t : new TileEntity[]{purifier, infuser, chamber, washer}) {
            IStrictEnergyStorage power = (IStrictEnergyStorage)t;
            power.setEnergy(power.getMaxEnergy());
        }
        TileEntityChemicalWasher sink = (TileEntityChemicalWasher)washer;
        TileEntityChemicalDissolutionChamber source = (TileEntityChemicalDissolutionChamber)chamber;
        int oxygen = oxygenBefore - ((TileEntityAdvancedElectricMachine)purifier).gasTank.getStored();
        int acid = acidBefore - source.injectTank.getStored();
        int carbon = 10 - ((TileEntityMetallurgicInfuser)infuser).infuseStored.getAmount();
        int dirtyMade = total + source.outputTank.getStored();
        int cleanMade = sink.outputTank.getStored();
        if (tick % 50 == 0 || cleanMade > 0)
            System.out.println("GAS tick=" + tick + " oxygen=" + oxygen + " carbon=" + carbon + " acid=" + acid
                    + " dirty=" + dirtyMade + " washed=" + cleanMade + " gated=" + progress(TEAM, 6));
        for (int i = 0; i <= 8; i++) check(progress(RIVAL, i) == 0, "rival");
        check(progress(TEAM, 0) == oxygen, "oxygen " + oxygen + " vs " + progress(TEAM, 0));
        check(progress(TEAM, 1) == carbon, "carbon " + carbon + " vs " + progress(TEAM, 1));
        check(progress(TEAM, 2) == acid, "acid " + acid + " vs " + progress(TEAM, 2));
        check(progress(TEAM, 3) == dirtyMade, "dirty " + dirtyMade + " vs " + progress(TEAM, 3));
        check(progress(TEAM, 5) == cleanMade && progress(TEAM, 7) == total - sink.inputTank.getStored(), "wash");
        check(progress(TEAM, 8) == 0, "wrong gas");
        if (dirtyMade > 0 && total == 0) {
            check(source.outputTank.getGasType() == dirty, "iron ore");
            total = dirtyMade;
            sink.inputTank.setGas(source.outputTank.draw(total, true));
            sink.fluidTank.fill(new FluidStack(FluidRegistry.WATER, 1000), true);
        }
        if (cleanMade > 0 && washed == 0) {
            washed = cleanMade;
            check(progress(TEAM, 6) == 0, "first wash unlocked and credited");
        }
        if (cleanMade > washed && oxygen > 0 && carbon == 6 && acid > 0
                && ((IInventory)purifier).getStackInSlot(2).getItem() == Items.STICK) {
            check(progress(TEAM, 6) == cleanMade - washed, "later wash");
            check(((IInventory)infuser).getStackInSlot(3).getItem() == Items.APPLE, "infusion item");
            System.out.println("GAS PASS every tick matched physical deltas, rival zero");
            server.initiateShutdown();
        }
        check(tick < 600, "timeout");
    }
}
