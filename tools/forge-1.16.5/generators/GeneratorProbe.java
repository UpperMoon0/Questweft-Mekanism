package dev.nstut.validation;

import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.task.Task;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.UUID;

/** Separate observer mod in disposable servers only. Neither Questweft artifact is modified. */
@Mod("q16generatortest")
@Mod.EventBusSubscriber(modid="q16generatortest")
public final class GeneratorProbe {
    private static int ticks;
    private static UUID id(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:"+name).getBytes(StandardCharsets.UTF_8));
    }
    private static void check(boolean ok,String why) {
        if (!ok) throw new AssertionError(why);
    }
    @SubscribeEvent public static void inspect(TickEvent.ServerTickEvent e) {
        if (e.phase!=TickEvent.Phase.END || ++ticks!=40 || !Files.isRegularFile(Paths.get("disposable-only"))) return;
        String stage=System.getProperty("q16.phase","");
        boolean absent=stage.equals("absent");
        check(ModList.get().isLoaded("mekanismgenerators")!=absent,"wrong mod set");
        ServerQuestFile f=ServerQuestFile.INSTANCE;
        TeamData a=f.getData(id("WeftA")), b=f.getData(id("WeftB"));
        for (int i=0;i<30;i++) {
            Task task=f.getTask(0x767100+i);
            check(task!=null && task.quest.id==0x767001,"task or parent lost "+i);
            boolean inert=absent && i<28;
            String name=task.getClass().getSimpleName();
            check(name.equals(inert ? "StoredObjective" : "MeasurementTask"),"class "+name);
            if (inert) check(task.title.startsWith("Restore Mekanism Generators") &&
                    !task.checkOnLogin() && task.autoSubmitOnPlayerTick()==0,"active or mislabelled "+task.title);
            if (stage.equals("present")) a.setProgress(task,i+1L);
            check(a.getProgress(task)==i+1L && b.getProgress(task)==0 && task.getMaxProgress()==1200+i,
                    "progress "+i+" "+a.getProgress(task)+"/"+task.getMaxProgress());
            System.out.println("Q16_LOADED "+task.getCodeString()+" "+name+" "+a.getProgress(task)+"/"+task.getMaxProgress()+" rival=0");
        }
        a.save();
        b.save();
        f.save();
        f.saveNow();
        System.out.println("Q16_SAVED "+stage+" inert="+(absent ? 28 : 0));
    }
}
