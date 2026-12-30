package dev.nstut.questweft;

import dev.ftb.mods.ftbquests.quest.*;
import dev.ftb.mods.ftbquests.quest.task.*;
import dev.nstut.questweft.api.EditorRules;
import net.minecraft.util.ResourceLocation;
import mekanism.api.Action;
import mekanism.api.inventory.AutomationType;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.content.blocktype.FactoryType;
import mekanism.common.content.sps.SPSMultiblockData;
import mekanism.common.registries.*;
import mekanism.common.tier.FactoryTier;
import mekanism.common.tile.base.TileEntityMekanism;
import mekanism.common.tile.machine.*;
import mekanism.common.tile.multiblock.*;
import net.minecraft.block.Block;
import net.minecraft.item.*;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.server.ServerLifecycleHooks;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

@Mod.EventBusSubscriber(modid="questweft_mekanism")
public final class LineCheck {
    private static final BlockPos CENTER = new BlockPos(5,100,5), PORT = CENTER.above(3);
    private static final BlockPos BASE = new BlockPos(1,113,1);
    private static final Map<String,Task> goals = new LinkedHashMap<>();
    private static TileEntityChemicalOxidizer oxidizer;
    private static TileEntityChemicalCrystallizer crystallizer;
    private static TileEntityMekanism standalone, factory;
    private static TileEntitySPSPort port;
    private static TeamData owner, rival;
    private static int time;
    private static boolean fed;
    private static final Map<BlockPos,Block> breached = new LinkedHashMap<>();

    private static void check(boolean value, String why) {
        if (!value) throw new AssertionError(why);
    }

    private static UUID id(String s) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:"+s).getBytes(StandardCharsets.UTF_8));
    }

    private static void goal(Quest quest, String name, String output) {
        String type = name.contains(":") ? name : "questweft_mekanism:" + name;
        Task task = TaskType.createTask(quest,type);
        task.id = 0x764100 + goals.size();
        CompoundNBT tag = new CompoundNBT();
        tag.putLong("count",100000);
        tag.putLong("threshold",100000);
        tag.putString("scope","LINKED");
        if (task instanceof MeasurementTask) {
            if (output != null) tag.putString("filter",output);
        } else if (output != null) tag.putString("output",output);
        task.readData(tag);
        task.onCreated();
        goals.put(name,task);
    }

    private static void expect(String key, long expected) {
        Task task = goals.get(key);
        long actual = owner.getProgress(task);
        check(actual == expected && rival.getProgress(task)==0,key+" actual="+actual+" expected="+expected+" tick="+time);
    }

    private static void link(ServerWorld w, TileEntity tile) {
        check(tile != null && Bindings.of(w.getServer()).add(owner.uuid,tile),"link "+tile);
    }

    private static TileEntityMekanism place(ServerWorld w, int x, Block block) {
        BlockPos p = BASE.east(x);
        w.setBlockAndUpdate(p,block.defaultBlockState());
        TileEntityMekanism tile = (TileEntityMekanism)w.getBlockEntity(p);
        link(w,tile);
        return tile;
    }

    private static void selector(String name,String valid) {
        EditorRules.Rule rule=EditorRules.forMetric(new ResourceLocation("questweft_mekanism:"+name));
        check(rule.kind()==EditorRules.Kind.BLOCK && rule.problem("").isEmpty()
                && rule.problem("mekanism:"+valid).isEmpty() && !rule.problem("mekanism:energized_smelter").isEmpty(),name);
    }

    private static void staleFilters() {
        for (String name : new String[]{"chemical_production","chemical_consumption","sps_polonium_consumed","sps_antimatter_produced"}) {
            Task task=goals.get(name);
            CompoundNBT valid=new CompoundNBT();
            task.writeData(valid);
            ResourceLocation key=new ResourceLocation("questweft_mekanism",name);
            for (String field : new String[]{"recipe","input"}) {
                if (field.equals("input") && name.equals("chemical_production")) continue;
                CompoundNBT stale=valid.copy();
                stale.putString(field,field.equals("recipe") ? "mekanism:test" : "minecraft:bread");
                task.readData(stale);
                // Even a provider offering exactly the stale evidence must not bypass validation.
                ProcessingTask.quantity(oxidizer,key,new Object(),new ResourceLocation("mekanism:test"),
                        new ItemStack(Items.BREAD),ItemStack.EMPTY,stale.getString("output"),1);
                expect(name,0);
            }
            if (name.equals("chemical_production")) valid.putString("input","mekanism:dust_lithium");
            task.readData(valid);
        }
        System.out.println("Q16_STALE matching unsupported recipes=4 inputs=3 rejected, cleared before machines start");
    }

    private static void build(ServerWorld w) {
        ServerQuestFile file = ServerQuestFile.INSTANCE;
        owner = file.getData(id("WeftA"));
        rival = file.getData(id("WeftB"));
        Chapter ch = new Chapter(file,file.defaultChapterGroup);
        ch.id=0x764001;
        ch.onCreated();
        Quest q = new Quest(ch);
        q.id=0x764002;
        q.onCreated();
        selector("factory_lanes","basic_smelting_factory");
        selector("factory_usage","elite_crushing_factory");
        selector("miner_active","digital_miner");
        selector("matrix_cells","induction_port");
        selector("matrix_providers","induction_casing");
        goal(q,"chemical_stock","mekanism:lithium");
        MeasurementTask stock=(MeasurementTask)goals.get("chemical_stock");
        for (String bad : new String[]{"","BAD:ID","minecraft:water","mekanism:empty","mekanism:not_present"})
            check(!stock.presentation.problem(bad).isEmpty(),"accepted " + bad);
        check(stock.presentation.problem("mekanism:lithium").isEmpty(),"valid gas");
        System.out.println("Q16_SELECTORS five block types valid/invalid, lithium valid, five bad chemicals rejected");
        goal(q,"chemical_production","mekanism:lithium");
        goal(q,"chemical_consumption","mekanism:lithium");
        goal(q,"questweft:item_production","mekanism:dust_lithium");
        goal(q,"machine_processing","minecraft:iron_ingot");
        goal(q,"factory_processing","minecraft:iron_ingot");
        goal(q,"sps_polonium_consumed","mekanism:polonium");
        goal(q,"sps_antimatter_produced","mekanism:antimatter");
        for (String key : new String[]{"sps_formed","matrix_formed","matrix_cells","matrix_providers",
                "boiler_formed","boiler_heaters","evaporation_formed","evaporation_height","factory_lanes"})
            goal(q,key,null);
        file.refreshIDMap();
        file.save();
        oxidizer=(TileEntityChemicalOxidizer)place(w,0,MekanismBlocks.CHEMICAL_OXIDIZER.getBlock());
        crystallizer=(TileEntityChemicalCrystallizer)place(w,2,MekanismBlocks.CHEMICAL_CRYSTALLIZER.getBlock());
        standalone=place(w,4,MekanismBlocks.ENERGIZED_SMELTER.getBlock());
        factory=place(w,6,MekanismBlocks.getFactory(FactoryTier.BASIC,FactoryType.SMELTING).getBlock());
        for (int x=-3;x<=3;x++) for (int y=-3;y<=3;y++) for (int z=-3;z<=3;z++) {
            int ax=Math.abs(x), ay=Math.abs(y), az=Math.abs(z);
            if (Math.max(ax,Math.max(ay,az))!=3 || ax+ay+az>7) continue;
            BlockPos p=CENTER.offset(x,y,z);
            w.setBlockAndUpdate(p,(PORT.equals(p) ? MekanismBlocks.SPS_PORT : MekanismBlocks.SPS_CASING).getBlock().defaultBlockState());
        }
        w.setBlockAndUpdate(PORT.below(),MekanismBlocks.SUPERCHARGED_COIL.getBlock().defaultBlockState());
        port=(TileEntitySPSPort)w.getBlockEntity(PORT);
        BlockPos matrix=BASE.south(4), boiler=matrix.east(5), evap=boiler.east(5);
        for (int x=0;x<3;x++) for (int y=0;y<6;y++) for (int z=0;z<3;z++) {
            boolean middle=x==1 && z==1;
            if (y<4) w.setBlockAndUpdate(matrix.offset(x,y,z),(!middle || y==0 || y==3 ? MekanismBlocks.INDUCTION_CASING :
                    y==1 ? MekanismBlocks.BASIC_INDUCTION_CELL : MekanismBlocks.BASIC_INDUCTION_PROVIDER).getBlock().defaultBlockState());
            if (!middle || y==0 || y==5)
                w.setBlockAndUpdate(boiler.offset(x,y,z),MekanismBlocks.BOILER_CASING.getBlock().defaultBlockState());
            else if (y==1 || y==3)
                w.setBlockAndUpdate(boiler.offset(x,y,z),(y==1 ? MekanismBlocks.SUPERHEATING_ELEMENT : MekanismBlocks.PRESSURE_DISPERSER).getBlock().defaultBlockState());
        }
        for (int x=0;x<4;x++) for (int y=0;y<4;y++) for (int z=0;z<4;z++) {
            if (y!=0 && x!=0 && z!=0 && x!=3 && z!=3) continue;
            w.setBlockAndUpdate(evap.offset(x,y,z),(x==1 && y==1 && z==0 ? MekanismBlocks.THERMAL_EVAPORATION_CONTROLLER :
                    MekanismBlocks.THERMAL_EVAPORATION_BLOCK).getBlock().defaultBlockState());
        }
        for (BlockPos p : new BlockPos[]{matrix,boiler,evap}) {
            link(w,w.getBlockEntity(p));
            link(w,w.getBlockEntity(p.east()));
        }
    }

    private static IInventorySlot slot(TileEntityMekanism tile, int i) {
        return tile.getInventorySlots(null).get(i);
    }

    private static void power(TileEntityMekanism tile) {
        IEnergyContainer energy=tile.getEnergyContainers(null).get(0);
        energy.setEnergy(energy.getMaxEnergy());
    }

    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e) {
        if (!Boolean.getBoolean("q16.lines") || e.phase != TickEvent.Phase.END || ++time>850) return;
        MinecraftServer server=ServerLifecycleHooks.getCurrentServer();
        ServerWorld w=server.overworld();
        if (time==5) {
            check(server.isDedicatedServer() && !server.usesAuthentication() && Files.isRegularFile(Paths.get("disposable-only")),"sandbox");
            w.setChunkForced(0,0,true);
        }
        if (time==45) build(w);
        if (time<110) return;
        SPSMultiblockData sps=port.getMultiblock();
        if (time==110) {
            staleFilters();
            check(sps.isFormed(),"SPS");
            boolean master=false;
            for (BlockPos p : BlockPos.betweenClosed(CENTER.offset(-3,-3,-3),CENTER.offset(3,3,3))) {
                TileEntity tile=w.getBlockEntity(p);
                if (tile instanceof TileEntitySPSCasing && ((TileEntitySPSCasing)tile).isMaster()) {
                    link(w,tile);
                    master=true;
                }
            }
            check(master,"master");
            sps.inputTank.setStack(MekanismGases.POLONIUM.getStack(1000));
            slot(oxidizer,0).setStack(new ItemStack(MekanismItems.LITHIUM_DUST.get()));
            slot(standalone,0).setStack(new ItemStack(Items.IRON_ORE));
            slot(factory,0).setStack(new ItemStack(Items.IRON_ORE));
            slot(factory,2).setStack(new ItemStack(Items.IRON_ORE));
            slot(factory,3).setStack(new ItemStack(Items.COBBLESTONE,64));
        }
        if (time>125) {
            power(port);
            power(oxidizer);
            power(crystallizer);
            power(factory);
            power(standalone);
        }
        if (time==125 || time==200 || time==430 || time==650) {
            for (Task task:goals.values()) if (task instanceof MeasurementTask) {
                ((MeasurementTask)task).measure(owner,server);
                ((MeasurementTask)task).measure(rival,server);
            }
            System.out.println("Q16_LINES "+time+" "+goals.entrySet().stream().map(p->p.getKey()+"="+owner.getProgress(p.getValue()))
                    .collect(java.util.stream.Collectors.joining(" "))+" active="+factory.getActive());
            expect("sps_formed",1);
            expect("boiler_formed",1);
            expect("boiler_heaters",1);
            expect("evaporation_formed",1);
            expect("evaporation_height",4);
            expect("matrix_formed",1);
            expect("matrix_cells",1);
            expect("matrix_providers",1);
            if (time==200) expect("factory_lanes",1);
            if (time==430) {
                expect("factory_processing",1);
                slot(factory,3).setStack(ItemStack.EMPTY);
            }
        }
        if (!fed && !oxidizer.gasTank.isEmpty()) {
            check(oxidizer.gasTank.getStored()==100,"lithium gas");
            expect("chemical_production",100);
            ((MeasurementTask)goals.get("chemical_stock")).measure(owner,server);
            expect("chemical_stock",100);
            System.out.println("Q16_LITHIUM produced=100 stored=100 before transfer");
            check(crystallizer.inputTank.getGasTank().insert(oxidizer.gasTank.extract(100,Action.EXECUTE,AutomationType.INTERNAL),
                    Action.EXECUTE,AutomationType.INTERNAL).isEmpty(),"transfer");
            fed=true;
        }
        if (time==650) {
            check(fed && slot(crystallizer,1).getStack().getItem()==MekanismItems.LITHIUM_DUST.get(),"crystal");
            expect("chemical_stock",0);
            expect("chemical_consumption",100);
            expect("questweft:item_production",1);
            expect("machine_processing",1);
            expect("factory_processing",2);
            expect("sps_polonium_consumed",1000);
            expect("sps_antimatter_produced",1);
            check(sps.inputTank.isEmpty() && sps.outputTank.getStored()==1,"SPS physical");
            breached.put(CENTER.below(3),MekanismBlocks.SPS_CASING.getBlock());
            breached.put(BASE.south(5).east(),MekanismBlocks.INDUCTION_CASING.getBlock());
            breached.put(BASE.south(5).east(6),MekanismBlocks.BOILER_CASING.getBlock());
            breached.put(BASE.south(5).east(11),MekanismBlocks.THERMAL_EVAPORATION_BLOCK.getBlock());
            breached.forEach((pos,block)->{
                check(w.getBlockState(pos).getBlock()==block,"casing "+pos);
                w.removeBlock(pos,false);
            });
        }
        if (time==715 || time==815) {
            for (String key:new String[]{"sps_formed","matrix_formed","boiler_formed","evaporation_formed"}) {
                MeasurementTask task=(MeasurementTask)goals.get(key);
                task.measure(owner,server);
                task.measure(rival,server);
                expect(key,time==715 ? 0 : 1);
            }
            expect("sps_polonium_consumed",1000);
            expect("sps_antimatter_produced",1);
            if (time==715) {
                System.out.println("Q16_BREAK four breached shells unavailable");
                breached.forEach((pos,block)->w.setBlockAndUpdate(pos,block.defaultBlockState()));
                return;
            }
            System.out.println("Q16_PASS lines rival=0 reformed=4 no_sps_replay");
            server.halt(false);
        }
    }
}
