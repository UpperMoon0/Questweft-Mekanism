package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.ProcessingTask;
import dev.nstut.questweft.api.Metrics;
import dev.nstut.questweft.api.Processing;
import mekanism.common.content.sps.SPSMultiblockData;
import mekanism.common.tile.prefab.TileEntityMultiblock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;

/** Exact chemical quantities. Use the native task's output filter for the measured chemical ID. */
public final class ChemicalEvents {
    private static final ResourceLocation MADE = ResourceLocation.parse(QuestweftMekanism.ID + ":chemical_production");
    private static final ResourceLocation USED = ResourceLocation.parse(QuestweftMekanism.ID + ":chemical_consumption");
    private static final ResourceLocation SPS_INPUT = ResourceLocation.parse(QuestweftMekanism.ID + ":sps_polonium_consumed");
    private static final ResourceLocation SPS_OUTPUT = ResourceLocation.parse(QuestweftMekanism.ID + ":sps_antimatter_produced");

    public static final ResourceLocation GAS = ResourceLocation.parse(QuestweftMekanism.ID + ":gas_consumed");
    public static final ResourceLocation SLURRY = ResourceLocation.parse(QuestweftMekanism.ID + ":slurry_produced");
    public static final ResourceLocation PIGMENT = ResourceLocation.parse(QuestweftMekanism.ID + ":pigment_extracted");
    public static final ResourceLocation PAINT = ResourceLocation.parse(QuestweftMekanism.ID + ":pigment_used");
    public static final ResourceLocation INFUSE = ResourceLocation.parse(QuestweftMekanism.ID + ":infusion_consumed");
    public static final ResourceLocation WASH_INPUT = ResourceLocation.parse(QuestweftMekanism.ID + ":slurry_consumed");
    public static final ResourceLocation WASH_OUTPUT = ResourceLocation.parse(QuestweftMekanism.ID + ":slurry_washed");

    private ChemicalEvents() {}

    public static void commit(BlockEntity machine, ResourceLocation task, Object token, mekanism.api.chemical.Chemical chemical,
                              long amount, ItemStack input) {
        var id = mekanism.api.MekanismAPI.CHEMICAL_REGISTRY.getKey(chemical);
        if (amount > 0 && id != null && !id.equals(mekanism.api.MekanismAPI.EMPTY_CHEMICAL_KEY.location()))
            ProcessingTask.quantity(machine, task, token, null, input, ItemStack.EMPTY, id.toString(), amount);
    }

    static void register() {
        Processing.registerChemical(GAS.toString(), "minecraft:item/glass_bottle", ProviderRules::chemicals, true);
        Processing.registerChemical(SLURRY.toString(), "minecraft:item/iron_ore", ProviderRules::chemicals, true);
        Processing.registerChemical(PIGMENT.toString(), "minecraft:item/red_dye", ProviderRules::chemicals, true);
        Processing.registerChemical(PAINT.toString(), "minecraft:item/blue_dye", ProviderRules::chemicals, true);
        Processing.registerChemical(INFUSE.toString(), "minecraft:item/redstone", ProviderRules::chemicals, true);
        Processing.registerChemical(WASH_INPUT.toString(), "minecraft:item/raw_iron", ProviderRules::chemicals);
        Processing.registerChemical(WASH_OUTPUT.toString(), "minecraft:item/water_bucket", ProviderRules::chemicals);
        Processing.registerChemical(MADE.toString(), "minecraft:item/blaze_powder", ProviderRules::chemicals, true);
        Processing.registerChemical(USED.toString(), "minecraft:item/quartz", ProviderRules::chemicals);
        Processing.registerChemical(SPS_OUTPUT.toString(), "minecraft:item/nether_star",
                () -> java.util.Map.of("mekanism:antimatter", mekanism.common.registries.MekanismChemicals.ANTIMATTER.get().getTextComponent()));
        Processing.registerChemical(SPS_INPUT.toString(), "minecraft:item/slime_ball",
                () -> java.util.Map.of("mekanism:polonium", mekanism.common.registries.MekanismChemicals.POLONIUM.get().getTextComponent()));
        Metrics.register(QuestweftMekanism.ID + ":sps_master", "minecraft:item/nether_star", (tile, filter) -> {
            if (!filter.isEmpty() || !(tile instanceof TileEntityMultiblock<?>)) return -1;
            TileEntityMultiblock<?> part = (TileEntityMultiblock<?>) tile;
            if (!(part.getMultiblock() instanceof SPSMultiblockData) || !part.getMultiblock().isFormed()) return -1;
            return part.isMaster() ? 1 : 0;
        });
    }

    public static void emit(BlockEntity tile, boolean production, Object token, String chemical, long amount, ItemStack input) {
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
