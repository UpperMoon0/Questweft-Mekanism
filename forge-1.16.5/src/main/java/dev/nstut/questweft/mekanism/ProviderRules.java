package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.api.EditorRules;
import net.minecraftforge.registries.ForgeRegistries;

final class ProviderRules {
    private ProviderRules() {}

    static void register() {
        EditorRules.register("questweft_mekanism:machine_active", EditorRules.Kind.BLOCK, true, false,
                "questweft.editor.machine", id -> mekanism.common.block.attribute.Attribute.has(
                        ForgeRegistries.BLOCKS.getValue(id), mekanism.common.block.attribute.AttributeStateActive.class));
        EditorRules.register("questweft_mekanism:qio_stock", EditorRules.Kind.ITEM, true, false,
                "questweft.editor.item", id -> true);
    }
}
