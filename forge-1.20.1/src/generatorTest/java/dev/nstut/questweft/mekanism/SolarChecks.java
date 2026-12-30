package dev.nstut.questweft.mekanism;

import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import java.util.UUID;
import mekanism.api.math.FloatingLong;
import mekanism.common.config.MekanismConfig;
import mekanism.generators.common.registries.GeneratorsBlocks;
import mekanism.generators.common.tile.TileEntitySolarGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

final class SolarChecks {
    static void start(GameTestHelper test) {
        var pos = new BlockPos(1, 12, 1);
        test.getLevel().setDayTime(6000);
        test.setBlock(pos, GeneratorsBlocks.SOLAR_GENERATOR.getBlock().defaultBlockState());
        var tile = (TileEntitySolarGenerator) test.getBlockEntity(pos);
        var energy = tile.getEnergyContainer();
        energy.setEnergy(energy.getMaxEnergy());
        var file = ServerQuestFile.INSTANCE;
        var team = file.getOrCreateTeamData(UUID.fromString("dfa4c241-d07b-3b4f-ab99-a93a859724db"));
        var chapter = new Chapter(63300, file, file.getDefaultChapterGroup());
        chapter.onCreated();
        var quest = new Quest(63301, chapter);
        quest.onCreated();
        var task = TaskTypes.TYPES.get(ResourceLocation.parse("questweft:energy_generation")).createTask(63302, quest);
        var settings = new CompoundTag();
        settings.putString("scope", "LINKED");
        settings.putLong("count", 100);
        task.readData(settings);
        task.onCreated();
        file.refreshIDMap();
        TransferChecks.link(test.getLevel().getServer(), team.getTeamId(), tile);
        var factor = MekanismConfig.general.forgeConversionRate.get();
        var disabled = MekanismConfig.general.blacklistForge;
        boolean original = disabled.get();
        Runnable clear = () -> energy.setEnergy(energy.getMaxEnergy().subtract(FloatingLong.create(10)));
        test.runAfterDelay(110, () -> {
            test.assertTrue(team.getProgress(task) == 0, "Full solar buffer credited power");
            clear.run();
        });
        test.runAfterDelay(120, () -> {
            test.assertTrue(energy.getNeeded().isZero() && team.getProgress(task) == 4, "Solar generation at 2.5 J/FE");
            MetricChecks.reloadRate(FloatingLong.create(5));
            clear.run();
        });
        test.runAfterDelay(130, () -> {
            MetricChecks.reloadRate(factor);
            test.assertTrue(energy.getNeeded().isZero() && team.getProgress(task) == 6, "Solar generation at 5 J/FE");
            disabled.set(true);
            clear.run();
        });
        test.runAfterDelay(140, () -> {
            disabled.set(original);
            test.assertTrue(energy.getNeeded().isZero() && team.getProgress(task) == 6, "Solar generation with FE off");
            System.out.println("SOLAR_FE full=0 three 10 J fills default=4 changed=2 disabled=0");
            TransferChecks.link(test.getLevel().getServer(), team.getTeamId(), null);
            task.deleteSelf();
            quest.deleteSelf();
            chapter.deleteSelf();
            file.refreshIDMap();
        });
    }
}
