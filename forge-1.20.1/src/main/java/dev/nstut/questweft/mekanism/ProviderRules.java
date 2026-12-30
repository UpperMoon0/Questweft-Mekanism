package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.api.EditorRules;
import net.minecraft.core.registries.BuiltInRegistries;

final class ProviderRules {
    private ProviderRules() {}

    static void register() {
        EditorRules.register("questweft_mekanism:chemical_stock", EditorRules.Kind.TEXT, false, false,
                "questweft_mekanism.editor.chemical", id -> true);
        // Oxidation and pigment extraction observe an actual consumed item. The other
        // chemical counters observe only tank deltas. None of these events carries a recipe ID.
        for (String id : java.util.List.of("chemical_production", "pigment_extracted",
                "qio_import", "qio_export", "transporter_delivery"))
            EditorRules.noRecipe("questweft_mekanism:" + id, true);
        for (String id : java.util.List.of("chemical_consumption", "slurry_used", "slurry_cleaned",
                "sps_polonium_consumed", "sps_antimatter_produced", "miner_output"))
            EditorRules.noRecipe("questweft_mekanism:" + id, false);
        EditorRules.chemicalOutput("questweft_mekanism:chemical_production", id -> ChemicalFilters.accepts("gas", id));
        EditorRules.chemicalOutput("questweft_mekanism:chemical_consumption", id -> ChemicalFilters.accepts("", id));
        EditorRules.chemicalOutput("questweft_mekanism:pigment_extracted", id -> ChemicalFilters.accepts("pigment", id));
        EditorRules.chemicalOutput("questweft_mekanism:slurry_used", id -> ChemicalFilters.accepts("slurry", id));
        EditorRules.chemicalOutput("questweft_mekanism:slurry_cleaned", id -> ChemicalFilters.accepts("slurry", id));
        EditorRules.chemicalOutput("questweft_mekanism:sps_polonium_consumed", "mekanism:polonium"::equals);
        EditorRules.chemicalOutput("questweft_mekanism:sps_antimatter_produced", "mekanism:antimatter"::equals);
        EditorRules.choices("questweft_mekanism:chemical_stock", ChemicalFilters::choices);
        EditorRules.choices("questweft_mekanism:chemical_production", () -> ChemicalFilters.choices("gas"));
        EditorRules.choices("questweft_mekanism:chemical_consumption", ChemicalFilters::choices);
        EditorRules.choices("questweft_mekanism:pigment_extracted", () -> ChemicalFilters.choices("pigment"));
        EditorRules.choices("questweft_mekanism:slurry_used", () -> ChemicalFilters.choices("slurry"));
        EditorRules.choices("questweft_mekanism:slurry_cleaned", () -> ChemicalFilters.choices("slurry"));
        EditorRules.choices("questweft_mekanism:sps_polonium_consumed", () -> java.util.List.of("mekanism:polonium"));
        EditorRules.choices("questweft_mekanism:sps_antimatter_produced", () -> java.util.List.of("mekanism:antimatter"));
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
        EditorRules.flag("questweft_mekanism:fission_forced_shutdown");
        EditorRules.register("questweft_mekanism:machine_active", EditorRules.Kind.BLOCK, true, false,
                "questweft.editor.machine", id -> mekanism.common.block.attribute.Attribute.has(
                        BuiltInRegistries.BLOCK.get(id), mekanism.common.block.attribute.AttributeStateActive.class));
        EditorRules.register("questweft_mekanism:qio_stock", EditorRules.Kind.ITEM, true, false,
                "questweft.editor.item", id -> true);
    }
}
