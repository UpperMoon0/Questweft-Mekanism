package dev.nstut.questweft.mekanism;

import com.feed_the_beast.ftbquests.quest.task.TaskType;
import dev.nstut.questweft.api.Metrics;
import mekanism.generators.common.FusionReactor;
import mekanism.generators.common.content.turbine.SynchronizedTurbineData;
import mekanism.generators.common.tile.reactor.TileEntityReactorBlock;
import mekanism.generators.common.tile.turbine.TileEntityTurbineCasing;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.event.RegistryEvent;

/** Loaded only with Mekanism Generators. Legacy ports expose shared fuel and energy buffers. */
final class GeneratorMetrics {
    private GeneratorMetrics() {}

    static boolean shared(Class<?> type) {
        return TileEntityReactorBlock.class.isAssignableFrom(type) || TileEntityTurbineCasing.class.isAssignableFrom(type);
    }

    static void register(RegistryEvent.Register<TaskType> event) {
        Metrics.register(event, LegacyMetrics.ID + ":fusion_burning", "minecraft:items/blaze_powder", (tile, filter) -> {
            FusionReactor reactor = fusion(tile);
            return reactor == null || !filter.isEmpty() ? -1 : (reactor.isBurning() ? 1 : 0);
        }, GeneratorMetrics::fusion);
        Metrics.register(event, LegacyMetrics.ID + ":fusion_plasma", "minecraft:items/blaze_powder", (tile, filter) -> {
            FusionReactor reactor = fusion(tile);
            return reactor == null || !filter.isEmpty() ? -1 : Quantities.whole(reactor.getPlasmaTemp());
        }, GeneratorMetrics::fusion);
        Metrics.register(event, LegacyMetrics.ID + ":fusion_case", "minecraft:items/blaze_powder", (tile, filter) -> {
            FusionReactor reactor = fusion(tile);
            return reactor == null || !filter.isEmpty() ? -1 : Quantities.whole(reactor.getCaseTemp());
        }, GeneratorMetrics::fusion);
        Metrics.register(event, LegacyMetrics.ID + ":fusion_fuel", "minecraft:items/blaze_powder", (tile, filter) -> {
            FusionReactor reactor = fusion(tile);
            return reactor == null || !filter.isEmpty() ? -1 : Quantities.whole(reactor.getFuelTank().getStored());
        }, GeneratorMetrics::fusion);
        turbineMetric(event, "turbine_formed", t -> 1);
        turbineMetric(event, "turbine_blades", t -> t.blades);
        turbineMetric(event, "turbine_condensers", t -> t.condensers);
        turbineMetric(event, "turbine_coils", t -> t.coils);
        turbineMetric(event, "turbine_vents", t -> t.vents);
        turbineMetric(event, "turbine_input", t -> t.lastSteamInput);
        Metrics.register(event, LegacyMetrics.ID + ":fusion_formed", "minecraft:items/blaze_powder",
                (tile, filter) -> filter.isEmpty() && fusion(tile) != null ? 1 : -1, GeneratorMetrics::fusion);
        Metrics.register(event, LegacyMetrics.ID + ":turbine_flow", "minecraft:items/feather", (tile, filter) -> {
            SynchronizedTurbineData turbine = turbine(tile);
            return turbine == null || !filter.isEmpty() ? -1 : turbine.clientFlow;
        }, GeneratorMetrics::turbine);
    }

    private static void turbineMetric(RegistryEvent.Register<TaskType> event, String name,
                                      java.util.function.ToLongFunction<SynchronizedTurbineData> read) {
        Metrics.register(event, LegacyMetrics.ID + ":" + name, "minecraft:items/feather", (tile, filter) -> {
            SynchronizedTurbineData data = turbine(tile);
            return data == null || !filter.isEmpty() ? -1 : read.applyAsLong(data);
        }, GeneratorMetrics::turbine);
    }

    private static FusionReactor fusion(TileEntity tile) {
        if (!(tile instanceof TileEntityReactorBlock)) return null;
        FusionReactor reactor = ((TileEntityReactorBlock)tile).fusionReactor;
        return reactor != null && reactor.isFormed() ? reactor : null;
    }

    private static SynchronizedTurbineData turbine(TileEntity tile) {
        return tile instanceof TileEntityTurbineCasing ? ((TileEntityTurbineCasing)tile).structure : null;
    }
}
