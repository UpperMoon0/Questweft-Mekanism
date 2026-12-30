package dev.nstut.questweft.mekanism;

import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import java.util.UUID;
import mekanism.api.math.FloatingLong;
import mekanism.common.config.MekanismConfig;
import mekanism.common.inventory.slot.InputInventorySlot;
import mekanism.common.registries.MekanismBlocks;
import mekanism.common.tile.machine.TileEntityEnergizedSmelter;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class EnergyChecks {
    static void start(GameTestHelper test) {
        parallel(test);
        var pos = new BlockPos(3, 8, 5);
        test.setBlock(pos, MekanismBlocks.ENERGIZED_SMELTER.getBlock().defaultBlockState());
        var machine = (TileEntityEnergizedSmelter) test.getBlockEntity(pos);
        var energy = machine.getEnergyContainer();
        var file = ServerQuestFile.INSTANCE;
        var team = file.getOrCreateTeamData(UUID.fromString("7bbdb0b1-1967-335b-be5d-3c1a10fe3328"));
        var rival = file.getOrCreateTeamData(UUID.fromString("825aeb94-1e3d-361c-9365-6e51a5ac3ebb"));
        var chapter = new Chapter(63200, file, file.getDefaultChapterGroup());
        chapter.onCreated();
        var quest = new Quest(63201, chapter);
        quest.onCreated();
        var next = new Quest(63202, chapter);
        next.onCreated();
        var spent = TaskTypes.TYPES.get(ResourceLocation.parse("questweft:energy_consumption")).createTask(63203, quest);
        var settings = new CompoundTag();
        long target = QuestweftMekanism.forgeEnergy(energy.getEnergyPerTick()) * machine.getTicksRequired();
        settings.putLong("count", target);
        settings.putString("scope", "LINKED");
        spent.readData(settings);
        spent.onCreated();
        var sum = TaskTypes.TYPES.get(ResourceLocation.parse("questweft:energy_consumption")).createTask(63206, quest);
        settings.putLong("count", target * 3);
        sum.readData(settings);
        sum.onCreated();
        var ratio = MekanismConfig.general.forgeConversionRate.get();
        var disabled = MekanismConfig.general.blacklistForge;
        boolean original = disabled.get();
        next.addDependency(spent);
        var open = TransferChecks.task(quest, 63204, "machine_output");
        var locked = TransferChecks.task(next, 63205, "machine_output");
        file.refreshIDMap();
        var input = machine.getInventorySlots(null).stream().filter(InputInventorySlot.class::isInstance)
                .findFirst().orElseThrow();
        TransferChecks.link(test.getLevel().getServer(), team.getTeamId(), machine);
        input.setStack(new ItemStack(Items.RAW_IRON));
        test.runAfterDelay(10, () -> {
            test.assertTrue(team.getProgress(spent) == 0 && team.getProgress(open) == 0, "Unpowered machine credit");
            energy.setEnergy(energy.getMaxEnergy());
        });
        test.runAfterDelay(240, () -> {
            test.assertTrue(team.getProgress(spent) == target && team.getProgress(sum) == target && target == 4000 && team.getProgress(open) == 1
                    && team.getProgress(locked) == 0, "Debit unlocked its own product, FE/open/locked "
                    + team.getProgress(spent) + "/" + team.getProgress(open) + "/" + team.getProgress(locked));
            System.out.println("SMELTER_UNLOCK finalFE=" + target + " dependent=0 open=1");
            MetricChecks.reloadRate(FloatingLong.create(5));
            input.setStack(new ItemStack(Items.RAW_IRON));
            energy.setEnergy(energy.getMaxEnergy());
        });
        test.runAfterDelay(475, () -> {
            MetricChecks.reloadRate(ratio);
            test.assertTrue(team.getProgress(sum) == 6000 && team.getProgress(open) == 2 && team.getProgress(locked) == 1
                    && rival.getProgress(spent) == 0 && rival.getProgress(locked) == 0, "Second smelting operation");
            System.out.println("SMELTER_NEXT 5 J/FE added=2000 dependent=1 open=2 rival=0");
            disabled.set(true);
            input.setStack(new ItemStack(Items.RAW_IRON));
            energy.setEnergy(energy.getMaxEnergy());
        });
        test.runAfterDelay(710, () -> {
            disabled.set(original);
            test.assertTrue(team.getProgress(sum) == 6000 && team.getProgress(open) == 3 && team.getProgress(locked) == 2,
                    "Disabled FE should leave item counts live");
            System.out.println("SMELTER_DISABLED added=0 dependent=2 open=3 rival=0");
            sum.deleteSelf();
            TransferChecks.link(test.getLevel().getServer(), team.getTeamId(), null);
            locked.deleteSelf();
            next.deleteSelf();
            spent.deleteSelf();
            open.deleteSelf();
            quest.deleteSelf();
            chapter.deleteSelf();
            file.refreshIDMap();
            test.succeed();
        });
    }

    private static void parallel(GameTestHelper test) {
        var pos = new BlockPos(5, 8, 5);
        var block = MekanismBlocks.getFactory(mekanism.common.tier.FactoryTier.BASIC,
                mekanism.common.content.blocktype.FactoryType.SMELTING);
        test.setBlock(pos, block.getBlock().defaultBlockState());
        var factory = (mekanism.common.tile.factory.TileEntityFactory<?>) test.getBlockEntity(pos);
        var lanes = ((dev.nstut.questweft.mekanism.mixin.FactoryAccess) factory).questweft$lanes();
        var file = ServerQuestFile.INSTANCE;
        var id = UUID.nameUUIDFromBytes("OfflinePlayer:WeftC".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var team = file.getOrCreateTeamData(id);
        var chapter = new Chapter(63210, file, file.getDefaultChapterGroup());
        chapter.onCreated();
        var quest = new Quest(63211, chapter);
        quest.onCreated();
        var output = TransferChecks.task(quest, 63212, "factory_output");
        var debit = TaskTypes.TYPES.get(ResourceLocation.parse("questweft:energy_consumption")).createTask(63213, quest);
        var settings = new CompoundTag();
        settings.putString("scope", "LINKED");
        settings.putLong("count", 50000);
        debit.readData(settings);
        debit.onCreated();
        file.refreshIDMap();
        TransferChecks.link(test.getLevel().getServer(), id, factory);
        test.assertTrue(lanes.length == 3, "Basic factory lane count");
        lanes[2].outputSlot().setStack(new ItemStack(Items.IRON_INGOT, 64));
        for (var lane : lanes) lane.inputSlot().setStack(new ItemStack(Items.RAW_IRON));
        var energy = factory.getEnergyContainer();
        energy.setEnergy(energy.getMaxEnergy());
        test.runAfterDelay(45, () -> test.assertTrue(QuestweftMekanism.factoryLanes(factory, "") == 2
                && team.getProgress(output) == 0, "Partial lanes"));
        test.runAfterDelay(225, () -> {
            long cost = QuestweftMekanism.forgeEnergy(energy.getEnergyPerTick()) * factory.getTicksRequired() * 2;
            test.assertTrue(team.getProgress(debit) == cost && team.getProgress(output) == 2
                    && lanes[2].inputSlot().getCount() == 1, "Factory first two lanes FE="
                    + team.getProgress(debit) + "/" + cost + " output=" + team.getProgress(output));
            System.out.println("FACTORY_ENERGY active=2 blocked=1 FE=" + cost + " output=2");
            lanes[2].outputSlot().setStack(ItemStack.EMPTY);
            energy.setEnergy(energy.getMaxEnergy());
        });
        test.runAfterDelay(470, () -> {
            test.assertTrue(team.getProgress(output) == 3 && lanes[2].outputSlot().getCount() == 1,
                    "Third lane after clearing blocked output");
            System.out.println("FACTORY_RETRY output=3");
            TransferChecks.link(test.getLevel().getServer(), id, null);
            output.deleteSelf();
            debit.deleteSelf();
            quest.deleteSelf();
            chapter.deleteSelf();
            file.refreshIDMap();
        });
    }
}
