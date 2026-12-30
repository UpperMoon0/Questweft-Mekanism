package dev.nstut.fixture;

import dev.ftb.mods.ftbquests.quest.*;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import dev.nstut.questweft.MeasurementTask;
import dev.nstut.questweft.UnavailableTask;
import java.util.UUID;
import java.nio.charset.StandardCharsets;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod("weftgeneratorscheck")
public final class GeneratorsCheck {
    private static final String[] TASKS = {
        "fusion_plasma", "fusion_case", "fusion_fuel", "fusion_burning", "fusion_formed",
        "fission_fuel", "fission_waste", "fission_damage", "fission_burn_rate", "fission_burning",
        "fission_boil", "fission_formed", "turbine_formed", "turbine_blades", "turbine_condensers",
        "turbine_coils", "turbine_vents", "turbine_input", "turbine_flow", "energy_stored"
    };
    private static final UUID OWNER = UUID.nameUUIDFromBytes("OfflinePlayer:GenTester".getBytes(StandardCharsets.UTF_8));
    public GeneratorsCheck() {
        NeoForge.EVENT_BUS.addListener(this::check);
    }

    private void check(ServerTickEvent.Post event) {
        var server = event.getServer();
        if (server.getTickCount() != 35) return;
        var file = ServerQuestFile.INSTANCE;
        String phase = System.getProperty("weft.phase");
        boolean initial = "author".equals(phase);
        boolean present = ModList.get().isLoaded("mekanismgenerators");
        if (present == "absent".equals(phase)) throw new AssertionError("Wrong profile");
        var team = file.getOrCreateTeamData(OWNER);
        if (initial) {
            if (file.getChapter(0x714001) != null) throw new AssertionError("Dirty chapter");
            var chapter = new Chapter(0x714001, file, file.getDefaultChapterGroup());
            chapter.onCreated();
            var quest = new Quest(0x714002, chapter);
            quest.onCreated();
            for (int i = 0; i < TASKS.length; i++) {
                var key = ResourceLocation.parse("questweft_mekanism:" + TASKS[i]);
                var task = TaskTypes.TYPES.get(key).createTask(0x714100 + i, quest);
                var tag = new CompoundTag();
                tag.putLong("threshold", 1L);
                tag.putInt("duration", 1200 + i);
                tag.putInt("grace", 10);
                tag.putString("scope", "LINKED");
                task.readData(tag, server.registryAccess());
                task.onCreated();
                team.setProgress(task, 7 + i);
            }
        }
        var chapter = file.getChapter(0x714001);
        if (chapter == null || chapter.getQuests().size() != 1 ||
                chapter.getQuests().getFirst().getTasks().size() != TASKS.length) throw new AssertionError("Lost chapter");
        int active = 0;
        for (int i = 0; i < TASKS.length; i++) {
            String id = "questweft_mekanism:" + TASKS[i];
            var task = file.getTask(0x714100 + i);
            boolean expected = present || i == TASKS.length - 1;
            if (task == null || team.getProgress(task) != 7 + i) throw new AssertionError("Lost progress " + id);
            if (expected) {
                if (!(task instanceof MeasurementTask) || task.getMaxProgress() != 1200 + i ||
                        task.getType() != TaskTypes.TYPES.get(ResourceLocation.parse(id))) throw new AssertionError(id);
                active++;
            } else if (!(task instanceof UnavailableTask) || task.getMaxProgress() != Long.MAX_VALUE
                    || task.autoSubmitOnPlayerTick() != 0) throw new AssertionError("Active fallback " + id);
            var data = new CompoundTag();
            task.writeData(data, server.registryAccess());
            if (data.getInt("duration") != 1200 + i || data.getInt("grace") != 10 ||
                    !"LINKED".equals(data.getString("scope")) || (!expected && !id.equals(data.getString("type"))))
                throw new AssertionError("Lost fields " + id + " " + data);
        }
        file.markDirty();
        file.saveNow();
        System.out.println("GEN_CHECK phase=" + phase + " active=" + active + " inert=" + (TASKS.length - active)
                + " progress=20 control=energy_stored");
        server.halt(false);
    }
}
