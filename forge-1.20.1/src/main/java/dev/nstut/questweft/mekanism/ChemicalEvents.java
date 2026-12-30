package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.api.Metrics;
import dev.nstut.questweft.api.Processing;
import mekanism.common.content.sps.SPSMultiblockData;
import mekanism.common.tile.prefab.TileEntityMultiblock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;

/** Exact chemical quantities. Use the native task's output filter for the measured chemical ID. */
public final class ChemicalEvents {
    private static final ResourceLocation MADE = new ResourceLocation(QuestweftMekanism.ID + ":chemical_production");
    private static final ResourceLocation USED = new ResourceLocation(QuestweftMekanism.ID + ":chemical_consumption");
    private static final ResourceLocation SPS_INPUT = new ResourceLocation(QuestweftMekanism.ID + ":sps_polonium_consumed");
    private static final ResourceLocation SPS_OUTPUT = new ResourceLocation(QuestweftMekanism.ID + ":sps_antimatter_produced");

    private ChemicalEvents() {}

    static void register() {
        Processing.registerChemical("questweft_mekanism:pigment_extracted", "minecraft:item/red_dye");
        Processing.registerChemical("questweft_mekanism:slurry_used", "minecraft:item/iron_ore");
        Processing.registerChemical("questweft_mekanism:slurry_cleaned", "minecraft:item/water_bucket");
        Processing.registerChemical(MADE.toString(), "minecraft:item/blaze_powder");
        Processing.registerChemical(USED.toString(), "minecraft:item/quartz");
        Processing.registerChemical(SPS_OUTPUT.toString(), "minecraft:item/nether_star");
        Processing.registerChemical(SPS_INPUT.toString(), "minecraft:item/slime_ball");
        Metrics.register(QuestweftMekanism.ID + ":sps_master", "minecraft:item/nether_star", (tile, filter) -> {
            if (!filter.isEmpty() || !(tile instanceof TileEntityMultiblock<?>)) return -1;
            TileEntityMultiblock<?> part = (TileEntityMultiblock<?>) tile;
            if (!(part.getMultiblock() instanceof SPSMultiblockData) || !part.getMultiblock().isFormed()) return -1;
            return part.isMaster() ? 1 : 0;
        });
    }

    public static String name(String family, ResourceLocation id) {
        return ChemicalFilters.name(family, id);
    }

    public static void transfer(BlockEntity tile, String key, Object token, String chemical, long amount, ItemStack input) {
        Processing.recordChemical(tile, QuestweftMekanism.ID + ":" + key, token, chemical, amount, input);
    }

    public static void emit(BlockEntity tile, boolean production, Object token, String chemical, long amount, ItemStack input) {
        if (amount <= 0 || chemical == null || chemical.isEmpty()) return;
        Processing.recordChemical(tile, (production ? MADE : USED).toString(), token, chemical, amount, input);
    }

    public static void conversion(BlockEntity tile, String chemical, long used, mekanism.api.chemical.gas.IGasTank out,
                                  long previous, ItemStack consumed) {
        long made = out.getStored() - previous;
        if (used <= 0 || made <= 0) return;
        var token = new Object();
        emit(tile, false, token, chemical, used, ItemStack.EMPTY);
        emit(tile, true, token, name("gas", out.getType().getRegistryName()), made, consumed);
    }

    public static void publish(TileEntityMultiblock<?> tile) {
        if (!tile.isMaster() || !(tile.getMultiblock() instanceof SPSMultiblockData)
                || !tile.getMultiblock().isFormed() || tile.getLevel() == null) return;
        SpsWindow window = ((SpsWindow.Source)tile.getMultiblock()).questweft$window();
        publishAmounts(tile, window, tile.getLevel().getGameTime());
    }

    static void publishAmounts(TileEntityMultiblock<?> tile, SpsWindow window, long now) {
        // One live reaction source per SPS. The window is also the stable same-tick deduplication token.
        long input = window.committed(now, false);
        long output = window.committed(now, true);
        if (input > 0) Processing.recordChemical(tile, SPS_INPUT.toString(), window, "mekanism:polonium", input);
        if (output > 0) Processing.recordChemical(tile, SPS_OUTPUT.toString(), window, "mekanism:antimatter", output);
    }
}
