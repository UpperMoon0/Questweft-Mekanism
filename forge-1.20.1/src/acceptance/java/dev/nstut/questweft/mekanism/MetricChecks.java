package dev.nstut.questweft.mekanism;

import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import dev.nstut.questweft.MeasurementTask;
import dev.nstut.questweft.api.Metrics;
import mekanism.api.math.FloatingLong;
import mekanism.common.config.MekanismConfig;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;

final class MetricChecks {
    // Exercise the probe held by the actual FTB task without registering fixture quests.
    static long read(String key, BlockEntity tile) {
        var file = ServerQuestFile.INSTANCE;
        var quest = new Quest(63800, new Chapter(63799, file, file.getDefaultChapterGroup()));
        var task = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_mekanism:" + key)).createTask(63801, quest);
        try {
            var field = MeasurementTask.class.getDeclaredField("probe");
            field.setAccessible(true);
            return ((Metrics.Probe) field.get(task)).read(tile, "");
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }

    // Simulate a Forge config reload. CachedResolvableConfigValue.set directly overwrites
    // the old rate and prevents the inverse-conversion listener from seeing the change.
    @SuppressWarnings("unchecked")
    private static void reloadRate(FloatingLong value) {
        var rate = MekanismConfig.general.forgeConversionRate;
        try {
            var field = mekanism.common.config.value.CachedValue.class.getDeclaredField("internal");
            field.setAccessible(true);
            var config = (net.minecraftforge.common.ForgeConfigSpec.ConfigValue<String>) field.get(rate);
            config.set(value.toString());
            rate.clearCache(false);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }

    static void energy(GameTestHelper test, String key, BlockEntity tile, long joules) {
        var ratio = MekanismConfig.general.forgeConversionRate;
        var disabled = MekanismConfig.general.blacklistForge;
        var original = ratio.get();
        boolean blocked = disabled.get();
        try {
            long initial = read(key + "_fe", tile);
            reloadRate(FloatingLong.create(5));
            long changed = read(key + "_fe", tile);
            disabled.set(true);
            long unavailable = read(key + "_fe", tile);
            System.out.println("Questweft " + key + " J, default FE, 5 J/FE, disabled "
                    + read(key, tile) + "/" + initial + "/" + changed + "/" + unavailable);
            test.assertTrue(read(key, tile) == joules && initial == joules * 2 / 5
                    && changed == joules / 5 && unavailable == -1, key + " conversion mismatch");
        } finally {
            disabled.set(blocked);
            reloadRate(original);
        }
    }
}
