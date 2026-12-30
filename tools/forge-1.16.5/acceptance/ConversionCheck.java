package dev.nstut.questweft;

import dev.ftb.mods.ftbquests.quest.*;
import dev.ftb.mods.ftbquests.quest.task.TaskType;
import mekanism.api.Action;
import mekanism.api.math.FloatingLong;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.registries.MekanismBlocks;
import mekanism.common.tile.base.TileEntityMekanism;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.energy.CapabilityEnergy;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.server.ServerLifecycleHooks;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.UUID;

@Mod.EventBusSubscriber(modid="questweft_mekanism")
public final class ConversionCheck {
    private static final BlockPos POS=new BlockPos(4,150,4);
    private static final String mode=System.getProperty("q16.energy");
    private static TeamData owner,rival;
    private static MeasurementTask task;
    private static int time;

    private static UUID id(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:"+name).getBytes(StandardCharsets.UTF_8));
    }
    private static void check(boolean ok,String why) {
        if (!ok) throw new AssertionError(why);
    }

    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e) {
        if (mode==null || e.phase!=TickEvent.Phase.END) return;
        ServerWorld w=ServerLifecycleHooks.getCurrentServer().overworld();
        if (++time==5) {
            check(w.getServer().isDedicatedServer() && !w.getServer().usesAuthentication()
                    && Files.isRegularFile(Paths.get("disposable-only")),"sandbox");
            check("changed".equals(mode) || "disabled".equals(mode),"mode");
            w.setChunkForced(0,0,true);
        }
        if (time==40) {
            ServerQuestFile file=ServerQuestFile.INSTANCE;
            owner=file.getData(id("WeftA"));
            rival=file.getData(id("WeftB"));
            Chapter ch=new Chapter(file,file.defaultChapterGroup);
            ch.id=0x768010;
            ch.onCreated();
            Quest q=new Quest(ch);
            q.id=0x768011;
            q.onCreated();
            task=(MeasurementTask)TaskType.createTask(q,"questweft_mekanism:energy_stored");
            task.id=0x768020;
            CompoundNBT tag=new CompoundNBT();
            tag.putLong("threshold",100000);
            tag.putString("scope","LINKED");
            task.readData(tag);
            task.onCreated();
            file.refreshIDMap();
            file.save();
            w.setBlockAndUpdate(POS,MekanismBlocks.BASIC_ENERGY_CUBE.getBlock().defaultBlockState());
            check(Bindings.of(w.getServer()).add(owner.uuid,w.getBlockEntity(POS)),"link");
        }
        if (time<75 || time>120) return;
        TileEntityMekanism cube=(TileEntityMekanism)w.getBlockEntity(POS);
        IEnergyStorage forge=cube.getCapability(CapabilityEnergy.ENERGY,Direction.WEST).orElse(null);
        boolean enabled="changed".equals(mode);
        check((forge!=null)==enabled,"Forge capability "+mode);
        if (time==75) {
            check(cube.getCapability(Capabilities.STRICT_ENERGY_CAPABILITY,Direction.WEST)
                    .orElseThrow(()->new AssertionError("native energy"))
                    .insertEnergy(FloatingLong.create(100),Action.EXECUTE).isZero(),"100 J");
            if (enabled) check(forge.getEnergyStored()==25 && forge.receiveEnergy(8,true)==8,"FE simulation");
        }
        if (enabled && time==95) check(forge.receiveEnergy(8,false)==8 && forge.getEnergyStored()==33,"8 FE into cube");
        if (time==85 || time==120) {
            long expected=enabled && time==120 ? 132 : 100;
            task.measure(owner,w.getServer());
            task.measure(rival,w.getServer());
            long joules=cube.getEnergyContainers(null).get(0).getEnergy().longValue();
            System.out.println("Q16_ENERGY mode="+mode+" tick="+time+" joules="+joules+
                    " FE="+(forge==null ? "absent" : forge.getEnergyStored())+
                    " owner="+owner.getProgress(task)+" rival="+rival.getProgress(task));
            check(joules==expected && owner.getProgress(task)==expected && rival.getProgress(task)==0,"energy snapshot");
        }
        if (time==120) {
            System.out.println("Q16_PASS conversion "+mode);
            w.getServer().halt(false);
        }
    }
}
