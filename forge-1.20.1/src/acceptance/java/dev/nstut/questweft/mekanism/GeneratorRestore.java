package dev.nstut.questweft.mekanism;

import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import dev.nstut.questweft.MeasurementTask;
import dev.nstut.questweft.MissingProviderTask;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

/** Dedicated, offline three-process test. Never included in the regular mod. */
@EventBusSubscriber(modid = QuestweftMekanism.ID)
public final class GeneratorRestore {
    private static final Path MARKER = Path.of("questweft-generator-test");
    private static final UUID OWNER = UUID.fromString("7bbdb0b1-1967-335b-be5d-3c1a10fe3328");
    private static final String TYPE = "questweft_mekanism:fission_burn_rate";
    private static int tick;

    private static void verify(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static CompoundTag settings() {
        var tag = new CompoundTag();
        tag.putString("scope", "RADIUS");
        tag.putString("aggregation", "HIGHEST");
        tag.putInt("radius", 33);
        tag.putString("dimension", "minecraft:overworld");
        // Opaque legacy filter. Even a nonmatching term must survive a missing provider.
        tag.putString("filter", "mekanismgenerators:fission_reactor_casing");
        tag.putLong("threshold", 1500);
        tag.putString("comparison", "MINIMUM");
        tag.putInt("grace", 7);
        tag.putInt("duration", 180);
        return tag;
    }

    @SubscribeEvent public static void run(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || tick < 0) return;
        if (!Files.isRegularFile(MARKER)) { tick = -1; return; }
        if (++tick != 20) return;
        try {
            tick = -1;
            var server = event.getServer();
            verify(server.isDedicatedServer() && !server.usesAuthentication(), "Disposable offline server required");
            String phase = Files.readString(MARKER).trim();
            verify(java.util.List.of("create", "missing", "restore").contains(phase), "Unknown phase");
            boolean missing = phase.equals("missing");
            verify(missing != ModList.get().isLoaded("mekanismgenerators"), "Generators profile mismatch");
            var file = ServerQuestFile.INSTANCE;
            var team = file.getOrCreateTeamData(OWNER);
            if (phase.equals("create")) {
                var chapter = new Chapter(63400, file, file.getDefaultChapterGroup());
                chapter.onCreated();
                var quest = new Quest(63401, chapter);
                quest.onCreated();
                var task = TaskTypes.TYPES.get(ResourceLocation.parse(TYPE)).createTask(63402, quest);
                task.readData(settings());
                task.onCreated();
                var other = TransferChecks.task(quest, 63403, "qio_export");
                file.refreshIDMap();
                team.setProgress(task, 73);
                team.setProgress(other, 4);
            }
            var task = file.getTask(63402);
            var other = file.getTask(63403);
            verify(task != null && other != null && task.getQuest().id == 63401 && task.getQuest().getChapter().id == 63400,
                    "Task or parent missing");
            verify(missing ? task instanceof MissingProviderTask : task instanceof MeasurementTask, "Unexpected task " + task);
            var data = new CompoundTag();
            task.writeData(data);
            var expected = settings();
            for (String key : expected.getAllKeys()) verify(expected.get(key).equals(data.get(key)), "Lost " + key + " in " + data);
            if (missing) {
                verify(TYPE.equals(data.getString("type")) && task.autoSubmitOnPlayerTick() == 0, "Dormant task type or ticking");
                task.submitTask(team, null, net.minecraft.world.item.ItemStack.EMPTY);
                team.setProgress(other, 6);
            }
            verify(team.getProgress(task) == 73 && team.getProgress(other) == (phase.equals("create") ? 4 : 6),
                    "Progress was lost");
            file.markDirty();
            file.saveNow();
            server.saveEverything(true, true, true);
            System.out.println("GENERATOR_PASS " + phase + " " + task.getClass().getSimpleName() + " id=" + task.id
                    + " progress=" + team.getProgress(task) + " unrelated=" + team.getProgress(other) + " " + data);
            server.halt(false);
        } catch (Throwable error) {
            error.printStackTrace();
            Runtime.getRuntime().halt(72);
        }
    }
}
