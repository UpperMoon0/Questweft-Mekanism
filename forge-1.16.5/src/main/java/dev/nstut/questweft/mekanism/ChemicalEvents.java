package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.ProcessingTask;
import dev.nstut.questweft.api.Metrics;
import dev.nstut.questweft.api.Processing;
import mekanism.api.MekanismAPI;
import mekanism.common.content.sps.SPSMultiblockData;
import mekanism.common.tile.prefab.TileEntityMultiblock;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

/** Exact chemical quantities. Use the native task's output filter for the measured chemical ID. */
public final class ChemicalEvents {
    private static final ResourceLocation MADE = new ResourceLocation(LegacyMetrics.ID + ":chemical_production");
    private static final ResourceLocation USED = new ResourceLocation(LegacyMetrics.ID + ":chemical_consumption");
    private static final ResourceLocation SPS_INPUT = new ResourceLocation(LegacyMetrics.ID + ":sps_polonium_consumed");
    private static final ResourceLocation SPS_OUTPUT = new ResourceLocation(LegacyMetrics.ID + ":sps_antimatter_produced");

    private ChemicalEvents() {}

    static void register() {
        Processing.register(MADE.toString(), "minecraft:item/blaze_powder");
        Processing.register(USED.toString(), "minecraft:item/quartz");
        Processing.register(SPS_OUTPUT.toString(), "minecraft:item/nether_star");
        Processing.register(SPS_INPUT.toString(), "minecraft:item/slime_ball");
        Metrics.register(LegacyMetrics.ID + ":sps_master", "minecraft:item/nether_star", (tile, filter) -> {
            if (!filter.isEmpty() || !(tile instanceof TileEntityMultiblock<?>)) return -1;
            TileEntityMultiblock<?> part = (TileEntityMultiblock<?>) tile;
            if (!(part.getMultiblock() instanceof SPSMultiblockData) || !part.getMultiblock().isFormed()) return -1;
            return part.isMaster() ? 1 : 0;
        });
    }

    public static String label(ResourceLocation id, String registry) {
        int matches = (MekanismAPI.gasRegistry().containsKey(id) ? 1 : 0)
                + (MekanismAPI.infuseTypeRegistry().containsKey(id) ? 1 : 0)
                + (MekanismAPI.pigmentRegistry().containsKey(id) ? 1 : 0)
                + (MekanismAPI.slurryRegistry().containsKey(id) ? 1 : 0);
        return matches > 1 ? registry + "/" + id : id.toString();
    }

    public static void emit(TileEntity tile, boolean production, Object token, String chemical, long amount, ItemStack input) {
        if (amount <= 0 || chemical == null || chemical.isEmpty()) return;
        ProcessingTask.quantity(tile, production ? MADE : USED, token, null, input, ItemStack.EMPTY, chemical, amount);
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
        if (input > 0) ProcessingTask.quantity(tile, SPS_INPUT, window, null, ItemStack.EMPTY, ItemStack.EMPTY, "mekanism:polonium", input);
        if (output > 0) ProcessingTask.quantity(tile, SPS_OUTPUT, window, null, ItemStack.EMPTY, ItemStack.EMPTY, "mekanism:antimatter", output);
    }
}
