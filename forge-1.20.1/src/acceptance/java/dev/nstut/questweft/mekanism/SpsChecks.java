package dev.nstut.questweft.mekanism;

import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.task.Task;
import dev.nstut.questweft.api.EditorRules;
import dev.nstut.questweft.api.Processing;
import java.util.UUID;
import mekanism.common.registries.MekanismItems;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

final class SpsChecks {
    private static final String IN = "sps_polonium_consumed";
    private static final String OUT = "sps_antimatter_produced";
    private static final String KEY = "questweft_mekanism:" + OUT;
    private final ServerQuestFile file = ServerQuestFile.INSTANCE;
    private final Chapter chapter = new Chapter(63830, file, file.getDefaultChapterGroup());
    private final Quest quest = new Quest(63831, chapter);
    private final TeamData owner = file.getOrCreateTeamData(UUID.fromString("7bbdb0b1-1967-335b-be5d-3c1a10fe3328"));
    private final TeamData rival = file.getOrCreateTeamData(UUID.fromString("825aeb94-1e3d-361c-9365-6e51a5ac3ebb"));
    private Task used;
    private Task made;

    void prepare(GameTestHelper test, BlockEntity master) {
        chapter.onCreated();
        quest.onCreated();
        var wildcard = TransferChecks.task(quest, 63832, OUT, "");
        file.refreshIDMap();
        TransferChecks.link(test.getLevel().getServer(), owner.getTeamId(), master);
        var key = ResourceLocation.parse(KEY);
        test.assertTrue(Processing.isChemical(key) && !EditorRules.inputSupported(key)
                && !EditorRules.recipeSupported(key) && EditorRules.validChemical(key, "mekanism:antimatter")
                && !EditorRules.validChemical(key, "mekanism:pellet_antimatter")
                && !EditorRules.validChemical(key, "mekanism:polonium")
                && EditorRules.choicesFor(key).equals(java.util.List.of("mekanism:antimatter")),
                "SPS output picker must only list gas");
        for (String path : java.util.List.of(IN, OUT, "chemical_production", "chemical_consumption",
                "pigment_extracted", "slurry_used", "slurry_cleaned")) {
            var id = ResourceLocation.parse("questweft_mekanism:" + path);
            var choices = EditorRules.choicesFor(id);
            test.assertTrue(Processing.isChemical(id) && !choices.isEmpty()
                    && choices.stream().allMatch(option -> EditorRules.validChemical(id, option))
                    && !EditorRules.validChemical(id, "mekanism:empty") && !EditorRules.validChemical(id, "minecraft:stone"),
                    "Chemical registry and picker disagree for " + path);
        }
        var empty = ResourceLocation.parse("mekanism:empty");
        test.assertTrue(ChemicalFilters.matches(empty) > 1 && !ChemicalFilters.accepts("", empty.toString())
                && !ChemicalFilters.accepts("", "gas/mekanism:empty"), "Ambiguous or empty selector");
        var token = new Object();
        Processing.record(master, KEY, token, null, ItemStack.EMPTY, new ItemStack(MekanismItems.ANTIMATTER_PELLET.asItem()));
        Processing.recordChemical(master, KEY, token, "mekanism:pellet_antimatter", 9);
        Processing.recordChemical(master, KEY, token, "mekanism:polonium", 9);
        test.assertTrue(owner.getProgress(wildcard) == 0, "Generic item or wrong chemical credited SPS");
        Processing.recordChemical(master, KEY, token, "mekanism:antimatter", 2);
        Processing.recordChemical(master, KEY, token, "mekanism:antimatter", 2);
        test.assertTrue(owner.getProgress(wildcard) == 2 && rival.getProgress(wildcard) == 0, "Token poisoned or duplicate credited");
        wildcard.deleteSelf();
        used = TransferChecks.task(quest, 63833, IN, "mekanism:polonium");
        made = TransferChecks.task(quest, 63834, OUT, "mekanism:antimatter");
        var edited = java.nio.file.Path.of("edited-sps.snbt");
        if (java.nio.file.Files.isRegularFile(edited)) {
            try {
                var data = net.minecraft.nbt.TagParser.parseTag(java.nio.file.Files.readString(edited));
                test.assertTrue(data.getString("output").equals("mekanism:antimatter")
                        && data.getLong("count") == 1000 && data.getString("scope").equals("LINKED")
                        && data.getString("recipe").isEmpty() && data.getString("input").isEmpty(),
                        "Unexpected client-authored SPS objective");
                made.readData(data);
                System.out.println("SPS_EDITOR loaded " + data);
            } catch (java.io.IOException | com.mojang.brigadier.exceptions.CommandSyntaxException failure) {
                throw new AssertionError(failure);
            }
        }
        file.refreshIDMap();
        file.markDirty();
        file.saveNow();
        for (var task : java.util.List.of(used, made)) {
            var tag = new CompoundTag();
            task.writeData(tag);
            task.readData(tag);
            test.assertTrue(tag.getString("output").equals(task == used ? "mekanism:polonium" : "mekanism:antimatter"),
                    "SPS save lost filter");
        }
        System.out.println("SPS_PICKER 7 registries validated, pellet/generic/wrong=0 same-token corrected=2 duplicate=0");
    }

    void check(GameTestHelper test, int amount, boolean finish) {
        test.assertTrue(owner.getProgress(used) == amount && owner.getProgress(made) == (amount == 0 ? 0 : 1)
                && rival.getProgress(used) == 0 && rival.getProgress(made) == 0,
                "SPS progress " + owner.getProgress(used) + "/" + owner.getProgress(made));
        if (finish) {
            System.out.println("SPS_NATIVE after save, conversion, output removal, idle and repair " + amount + "/1 rival=0");
            TransferChecks.link(test.getLevel().getServer(), owner.getTeamId(), null);
            made.deleteSelf();
            used.deleteSelf();
            quest.deleteSelf();
            chapter.deleteSelf();
            file.refreshIDMap();
        }
    }
}
