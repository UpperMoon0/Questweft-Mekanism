package dev.nstut.questweft;

import dev.ftb.mods.ftbquests.quest.*;
import dev.ftb.mods.ftbquests.quest.task.TaskType;
import dev.nstut.questweft.api.Metrics;
import mekanism.api.Action;
import mekanism.api.math.FloatingLong;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.lib.transmitter.ConnectionType;
import mekanism.common.tile.transmitter.TileEntityTransmitter;
import mekanism.common.registries.MekanismBlocks;
import mekanism.common.registries.MekanismGases;
import mekanism.common.tile.base.TileEntityMekanism;
import net.minecraft.block.Block;
import net.minecraft.fluid.Fluids;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.server.ServerLifecycleHooks;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

@Mod.EventBusSubscriber(modid="questweft_mekanism")
public final class NetworkCheck {
    private static final BlockPos[] BASE={new BlockPos(15,120,3), new BlockPos(15,120,6), new BlockPos(15,120,9)};
    private static final String[] IDS={"cable_nodes","pipe_nodes","tube_nodes","cable_energy","pipe_fluid","tube_chemical","pipe_transfer","tube_transfer"};
    private static final MeasurementTask[] GOALS=new MeasurementTask[IDS.length];
    private static TeamData owner,rival;
    private static int time;
    private static boolean sentWater,sentOxygen,done;

    private static UUID id(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:"+name).getBytes(StandardCharsets.UTF_8));
    }

    private static void check(boolean ok,String why) {
        if (!ok) throw new AssertionError(why);
    }

    private static Block segment(int i) {
        return i==0 ? MekanismBlocks.BASIC_UNIVERSAL_CABLE.getBlock() :
                i==1 ? MekanismBlocks.BASIC_MECHANICAL_PIPE.getBlock() : MekanismBlocks.BASIC_PRESSURIZED_TUBE.getBlock();
    }

    private static void build(ServerWorld w) {
        ServerQuestFile file=ServerQuestFile.INSTANCE;
        owner=file.getData(id("WeftA"));
        rival=file.getData(id("WeftB"));
        Chapter ch=new Chapter(file,file.defaultChapterGroup);
        ch.id=0x766010;
        ch.onCreated();
        Quest q=new Quest(ch);
        q.id=0x766011;
        q.onCreated();
        for (int i=0;i<IDS.length;i++) {
            MeasurementTask task=GOALS[i]=(MeasurementTask)TaskType.createTask(q,"questweft_mekanism:"+IDS[i]);
            task.id=0x766020+i;
            CompoundNBT tag=new CompoundNBT();
            tag.putLong("threshold",100000);
            tag.putString("scope","LINKED");
            task.readData(tag);
            task.onCreated();
        }
        file.refreshIDMap();
        file.save();
        // A disconnected transmitter face rejects insertion, even through a capability.
        w.setBlockAndUpdate(BASE[0].west(),MekanismBlocks.BASIC_ENERGY_CUBE.getBlock().defaultBlockState());
        w.setBlockAndUpdate(BASE[1].west(),MekanismBlocks.BASIC_FLUID_TANK.getBlock().defaultBlockState());
        w.setBlockAndUpdate(BASE[2].west(),MekanismBlocks.BASIC_CHEMICAL_TANK.getBlock().defaultBlockState());
        for (int i=0;i<3;i++) for (int j=0;j<3;j++) {
            BlockPos p=BASE[i].east(j);
            w.setBlockAndUpdate(p,segment(i).defaultBlockState());
            if (j==0) {
                TileEntityTransmitter pipe=(TileEntityTransmitter)w.getBlockEntity(p);
                pipe.getTransmitter().setConnectionTypeRaw(Direction.WEST,ConnectionType.PULL);
                pipe.getTransmitter().refreshConnections();
            }
            if (j!=1) check(Bindings.of(w.getServer()).add(owner.uuid,w.getBlockEntity(p)),"link");
        }
    }

    private static void supply(ServerWorld w,boolean simulate) {
        Action a=simulate ? Action.SIMULATE : Action.EXECUTE;
        TileEntity cable=w.getBlockEntity(BASE[0]), pipe=w.getBlockEntity(BASE[1]), tube=w.getBlockEntity(BASE[2]);
        check(cable.getCapability(Capabilities.STRICT_ENERGY_CAPABILITY,Direction.WEST).orElseThrow(()->new AssertionError("cable"))
                .insertEnergy(FloatingLong.create(100),a).isZero(),"energy");
        check(pipe.getCapability(CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY,Direction.WEST).orElseThrow(()->new AssertionError("pipe"))
                .fill(new FluidStack(Fluids.WATER,100),simulate ? FluidAction.SIMULATE : FluidAction.EXECUTE)==100,"water");
        check(tube.getCapability(Capabilities.GAS_HANDLER_CAPABILITY,Direction.WEST).orElseThrow(()->new AssertionError("tube"))
                .insertChemical(MekanismGases.OXYGEN.getStack(100),a).isEmpty(),"oxygen");
    }

    private static void observe(ServerWorld w,int nodes,long stock) {
        long[] actual=new long[IDS.length];
        for (int i=0;i<IDS.length;i++) {
            GOALS[i].measure(owner,w.getServer());
            GOALS[i].measure(rival,w.getServer());
            actual[i]=owner.getProgress(GOALS[i]);
            check(rival.getProgress(GOALS[i])==0,"rival");
        }
        System.out.println("Q16_NETWORK tick="+time+" owner="+Arrays.toString(actual)+" rival=0");
        for (int i=0;i<3;i++) {
            ResourceLocation key=new ResourceLocation("questweft_mekanism",IDS[i]);
            Object a=Metrics.identity(key,w.getBlockEntity(BASE[i])), b=Metrics.identity(key,w.getBlockEntity(BASE[i].east(2)));
            check(a!=null && b!=null && (a==b)==(nodes==3),"network identity "+i);
            check(actual[i]==nodes && actual[i+3]==stock,"network "+i);
        }
    }

    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e) {
        if (!Boolean.getBoolean("q16.networks") || done || e.phase!=TickEvent.Phase.END) return;
        ServerWorld w=ServerLifecycleHooks.getCurrentServer().overworld();
        if (++time==5) {
            check(w.getServer().isDedicatedServer() && !w.getServer().usesAuthentication()
                    && Files.isRegularFile(Paths.get("disposable-only")),"sandbox");
            w.setChunkForced(0,0,true);
            w.setChunkForced(1,0,true);
        }
        if (time==45) build(w);
        if (time==85) supply(w,true);
        if (time==100) {
            observe(w,3,0);
            supply(w,false);
        }
        if (time==120) observe(w,3,100);
        if (time==130) {
            w.setBlockAndUpdate(BASE[0].east(3),MekanismBlocks.BASIC_ENERGY_CUBE.getBlock().defaultBlockState());
            w.setBlockAndUpdate(BASE[1].east(3),MekanismBlocks.BASIC_FLUID_TANK.getBlock().defaultBlockState());
            w.setBlockAndUpdate(BASE[2].east(3),MekanismBlocks.BASIC_CHEMICAL_TANK.getBlock().defaultBlockState());
        }
        if (time>130 && time<=175) {
            for (int i=6;i<8;i++) {
                GOALS[i].measure(owner,w.getServer());
                GOALS[i].measure(rival,w.getServer());
                long value=owner.getProgress(GOALS[i]);
                check(rival.getProgress(GOALS[i])==0 && (value==0 || value==100),"transfer");
                if (value!=0) {
                    System.out.println("Q16_TRANSFER "+IDS[i]+"="+value+" rival=0");
                    if (i==6) sentWater=true;
                    else sentOxygen=true;
                }
            }
        }
        if (time==180) {
            observe(w,3,0);
            check(sentWater && sentOxygen,"missing delivery");
            TileEntityMekanism cube=(TileEntityMekanism)w.getBlockEntity(BASE[0].east(3));
            TileEntityMekanism water=(TileEntityMekanism)w.getBlockEntity(BASE[1].east(3));
            TileEntityMekanism gas=(TileEntityMekanism)w.getBlockEntity(BASE[2].east(3));
            check(cube.getEnergyContainers(null).get(0).getEnergy().longValue()==100
                    && water.getFluidTanks(null).get(0).getFluidAmount()==100
                    && gas.getGasTanks(null).get(0).getStored()==100,"receivers");
            for (BlockPos p:BASE) w.removeBlock(p.east(),false);
        }
        if (time==225) {
            observe(w,2,0);
            for (int i=0;i<3;i++) w.setBlockAndUpdate(BASE[i].east(),segment(i).defaultBlockState());
        }
        if (time==265) {
            observe(w,3,0);
            System.out.println("Q16_PASS networks");
            done=true;
            w.getServer().halt(false);
        }
    }
}
