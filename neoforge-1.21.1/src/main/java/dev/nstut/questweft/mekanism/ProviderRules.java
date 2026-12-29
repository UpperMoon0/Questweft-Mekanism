package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.api.EditorRules;
import net.minecraft.core.registries.BuiltInRegistries;

final class ProviderRules {
    private ProviderRules() {}

    static void register() {
        EditorRules.flag("questweft_mekanism:machine_active");
        EditorRules.flag("questweft_mekanism:miner_active");
        EditorRules.flag("questweft_mekanism:matrix_formed");
        EditorRules.flag("questweft_mekanism:boiler_formed");
        EditorRules.flag("questweft_mekanism:evaporation_formed");
        EditorRules.flag("questweft_mekanism:sps_formed");
        EditorRules.flag("questweft_mekanism:turbine_formed");
        EditorRules.flag("questweft_mekanism:fusion_formed");
        EditorRules.flag("questweft_mekanism:fission_formed");
        EditorRules.flag("questweft_mekanism:fusion_burning");
        EditorRules.flag("questweft_mekanism:fission_burning");
        EditorRules.register("questweft_mekanism:machine_active", EditorRules.Kind.BLOCK, true, false,
                "questweft.editor.machine", id -> mekanism.common.block.attribute.Attribute.has(
                        BuiltInRegistries.BLOCK.get(id), mekanism.common.block.attribute.AttributeStateActive.class));
        EditorRules.register("questweft_mekanism:qio_stock", EditorRules.Kind.ITEM, true, false,
                "questweft.editor.item", id -> true);
    }
}
