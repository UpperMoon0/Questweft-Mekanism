package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.api.EditorRules;
import net.minecraftforge.registries.ForgeRegistries;
import mekanism.common.block.prefab.BlockFactoryMachine.BlockFactory;
import mekanism.common.registries.MekanismBlocks;
import net.minecraft.block.Block;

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
                        ForgeRegistries.BLOCKS.getValue(id), mekanism.common.block.attribute.AttributeStateActive.class));
        EditorRules.noFilter("questweft_mekanism:sps_master");
        EditorRules.flag("questweft_mekanism:sps_master");
        for (String key : new String[]{"factory_lanes", "factory_usage"})
            EditorRules.register("questweft_mekanism:" + key, EditorRules.Kind.BLOCK, true, false,
                    "questweft_mekanism.editor.factory", id -> ForgeRegistries.BLOCKS.getValue(id) instanceof BlockFactory);
        EditorRules.register("questweft_mekanism:miner_active", EditorRules.Kind.BLOCK, true, false,
                "questweft_mekanism.editor.miner", id -> ForgeRegistries.BLOCKS.getValue(id) == MekanismBlocks.DIGITAL_MINER.getBlock());
        EditorRules.register("questweft_mekanism:qio_stock", EditorRules.Kind.ITEM, true, false,
                "questweft.editor.item", id -> true);
    }

    static void matrix(String name) {
        EditorRules.register("questweft_mekanism:" + name, EditorRules.Kind.BLOCK, true, false,
                "questweft_mekanism.editor.matrix", id -> {
                    Block block = ForgeRegistries.BLOCKS.getValue(id);
                    return block == MekanismBlocks.INDUCTION_CASING.getBlock() || block == MekanismBlocks.INDUCTION_PORT.getBlock();
                });
    }
}
