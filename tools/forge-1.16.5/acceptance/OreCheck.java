package dev.nstut.questweft;

import dev.ftb.mods.ftbquests.quest.*;
import dev.ftb.mods.ftbquests.quest.task.*;
import net.minecraft.util.ResourceLocation;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.pigment.PigmentStack;
import mekanism.common.inventory.slot.InputInventorySlot;
import mekanism.common.inventory.slot.OutputInventorySlot;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.content.blocktype.FactoryType;
import mekanism.common.registries.*;
import mekanism.common.tier.FactoryTier;
import mekanism.common.tile.base.TileEntityMekanism;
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
public final class OreCheck {
    private static final BlockPos BASE = new BlockPos(1,113,1);
    private static final Map<String,Task> goals = new LinkedHashMap<>();
    private static TeamData owner, rival;
    private static int time;
    private static void check(boolean value, String why) {
        if (!value) throw new AssertionError(why);
    }

    private static UUID id(String s) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:"+s).getBytes(StandardCharsets.UTF_8));
    }

    private static void goal(Quest quest, String name, String output) {
        goal(quest, name, output, name);
    }

    private static void goal(Quest quest, String name, String output, String key) {
        String type = name.contains(":") ? name : "questweft_mekanism:" + name;
        Task task = TaskType.createTask(quest,type);
        task.id = 0x765100 + goals.size();
        CompoundNBT tag = new CompoundNBT();
        tag.putLong("count",100000);
        tag.putLong("threshold",100000);
        tag.putString("scope","LINKED");
        if (task instanceof MeasurementTask) {
            if (output != null) tag.putString("filter",output);
        } else if (output != null) tag.putString("output",output);
        task.readData(tag);
        task.onCreated();
        goals.put(key,task);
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

    private static IInventorySlot slot(TileEntityMekanism tile, int i) {
        return tile.getInventorySlots(null).get(i);
    }

    private static void power(TileEntityMekanism tile) {
        IEnergyContainer energy=tile.getEnergyContainers(null).get(0);
        energy.setEnergy(energy.getMaxEnergy());
    }

    private static final TileEntityMekanism[] machines = new TileEntityMekanism[7];
    private static long oxygen;
    private static boolean done;

    private static IInventorySlot find(int machine, Class<?> type) {
        return machines[machine].getInventorySlots(null).stream().filter(type::isInstance).findFirst()
                .orElseThrow(()->new AssertionError("slot "+machine+" "+type));
    }

    private static IInventorySlot input(int i) { return find(i,InputInventorySlot.class); }
    private static IInventorySlot output(int i) { return find(i,OutputInventorySlot.class); }

    private static void build(ServerWorld w) {
        ServerQuestFile file = ServerQuestFile.INSTANCE;
        owner = file.getData(id("WeftA"));
        rival = file.getData(id("WeftB"));
        Chapter ch = new Chapter(file,file.defaultChapterGroup);
        ch.id=0x765001;
        ch.onCreated();
        Quest q = new Quest(ch);
        q.id=0x765002;
        q.onCreated();
        goal(q,"chemical_consumption","mekanism:carbon","carbon");
        goal(q,"chemical_consumption","mekanism:red","pigment");
        goal(q,"chemical_consumption","mekanism:oxygen");
        goal(q,"machine_processing",null);
        goal(q,"factory_processing",null);
        goal(q,"questweft:item_production","minecraft:iron_ingot");
        machines[0]=place(w,0,MekanismBlocks.PURIFICATION_CHAMBER.getBlock());
        machines[1]=place(w,2,MekanismBlocks.CRUSHER.getBlock());
        machines[2]=place(w,4,MekanismBlocks.ENRICHMENT_CHAMBER.getBlock());
        machines[3]=place(w,6,MekanismBlocks.ENERGIZED_SMELTER.getBlock());
        machines[4]=place(w,8,MekanismBlocks.METALLURGIC_INFUSER.getBlock());
        machines[5]=place(w,10,MekanismBlocks.PAINTING_MACHINE.getBlock());
        machines[6]=place(w,12,MekanismBlocks.getFactory(FactoryTier.BASIC,FactoryType.PURIFYING).getBlock());
        file.refreshIDMap();
        file.save();
    }

    private static long remaining() {
        return machines[0].getGasTanks(null).get(0).getStored() + machines[6].getGasTanks(null).get(0).getStored();
    }

    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e) {
        if (!Boolean.getBoolean("q16.ore") || done || e.phase != TickEvent.Phase.END) return;
        MinecraftServer server=ServerLifecycleHooks.getCurrentServer();
        ServerWorld w=server.overworld();
        if (++time==5) {
            check(server.isDedicatedServer() && !server.usesAuthentication() && Files.isRegularFile(Paths.get("disposable-only")),"sandbox");
            w.setChunkForced(0,0,true);
        }
        if (time==45) build(w);
        if (time<110) return;
        if (time==110) {
            input(0).setStack(new ItemStack(Items.IRON_ORE));
            input(4).setStack(new ItemStack(Items.IRON_INGOT));
            input(5).setStack(new ItemStack(Items.WHITE_WOOL));
            slot(machines[6],0).setStack(new ItemStack(Items.IRON_ORE));
            slot(machines[6],2).setStack(new ItemStack(Items.IRON_ORE));
            slot(machines[6],3).setStack(new ItemStack(Items.COBBLESTONE,64));
            for (int i:new int[]{0,6}) machines[i].getGasTanks(null).get(0).setStack(MekanismGases.OXYGEN.getStack(machines[i].getGasTanks(null).get(0).getCapacity()));
            oxygen=remaining();
            machines[4].getInfusionTanks(null).get(0).setStack(MekanismInfuseTypes.CARBON.getStack(10));
            machines[5].getPigmentTanks(null).get(0).setStack(new PigmentStack(MekanismAPI.pigmentRegistry().getValue(new ResourceLocation("mekanism:red")),256));
        }
        if (time>155) for (TileEntityMekanism machine:machines) power(machine);
        long used=oxygen-remaining();
        long infused=10-machines[4].getInfusionTanks(null).get(0).getStored();
        long dyed=256-machines[5].getPigmentTanks(null).get(0).getStored();
        if (time%100==0) System.out.println("Q16_ORE tick="+time+" oxygen="+used+" carbon="+infused+" red="+dyed+
                " machine="+owner.getProgress(goals.get("machine_processing"))+" factory="+owner.getProgress(goals.get("factory_processing"))+
                " ingots="+output(3).getStack());
        expect("chemical_consumption",used);
        expect("carbon",infused);
        expect("pigment",dyed);
        if (time<=155) check(used+infused+dyed==0,"unpowered");
        for (int i=0;i<3;i++) {
            IInventorySlot source=output(i), destination=input(i+1);
            if (source.getCount()>0 && destination.getCount()==0) {
                System.out.println("Q16_HANDOFF "+source.getStack());
                destination.setStack(source.getStack().copy());
                source.setStack(ItemStack.EMPTY);
            }
        }
        if (time==475) {
            expect("factory_processing",1);
            check(slot(machines[6],1).getCount()==3 && slot(machines[6],2).getCount()==1,"blocked lane");
            slot(machines[6],3).setStack(ItemStack.EMPTY);
        }
        if (output(3).getCount()==3) {
            expect("questweft:item_production",3);
            expect("machine_processing",12);
            expect("factory_processing",2);
            check(output(3).getStack().getItem()==Items.IRON_INGOT && slot(machines[6],3).getCount()==3,"iron output");
            check(used>0 && infused==10 && dyed==256 && output(4).getCount()==1 && output(5).getStack().getItem()==Items.RED_WOOL,"assists");
            System.out.println("Q16_PASS ore oxygen="+used+" carbon=10 pigment=256 machine=12 factory=2 ingots=3 rival=0");
            done=true;
            server.halt(false);
        }
        check(time<2300,"ore timeout");
    }
}
