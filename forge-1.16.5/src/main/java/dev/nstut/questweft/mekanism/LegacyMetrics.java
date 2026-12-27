package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.api.Metrics;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.registry.Registry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import mekanism.common.tile.base.TileEntityMekanism;
import mekanism.common.tile.factory.TileEntityFactory;
import mekanism.common.tile.machine.TileEntityDigitalMiner;
import mekanism.api.Upgrade;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.math.FloatingLong;
import mekanism.common.content.matrix.MatrixMultiblockData;
import mekanism.common.lib.multiblock.IMultiblock;
import mekanism.common.lib.multiblock.MultiblockData;
import mekanism.common.tile.multiblock.TileEntityInductionCell;
import net.minecraft.util.ResourceLocation;
import java.lang.reflect.Field;
import java.util.List;
import java.util.function.ToLongFunction;

@Mod(LegacyMetrics.ID)
public final class LegacyMetrics {
    static final String ID = "questweft_mekanism";

    public LegacyMetrics() {
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::setup);
    }

    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(LegacyMetrics::register);
    }

    private static boolean matches(TileEntity tile, String filter) {
        return filter.isEmpty() || filter.equals(Registry.BLOCK.getKey(tile.getBlockState().getBlock()).toString());
    }

    private static void register() {
        machine("factory_lanes", LegacyMetrics::factoryLanes);
        Metrics.register(ID + ":chemical_stock", "minecraft:item/glass_bottle", LegacyMetrics::chemical, LegacyMetrics::storage);
        Metrics.register(ID + ":energy_stored", "minecraft:item/redstone", LegacyMetrics::energy, LegacyMetrics::storage);
        matrix("matrix_formed", data -> 1);
        matrix("matrix_capacity", data -> data.getStorageCap().longValue());
        matrix("matrix_input", data -> data.getLastInput().longValue());
        matrix("matrix_output", data -> data.getLastOutput().longValue());
        matrix("matrix_cells", MatrixMultiblockData::getCellCount);
        matrix("matrix_providers", MatrixMultiblockData::getProviderCount);
        machine("machine_active", t -> t.isActivatable() ? (t.getActive() ? 1 : 0) : -1);
        machine("factory_usage", t -> t instanceof TileEntityFactory ? ((TileEntityFactory<?>)t).getLastUsage().longValue() : -1);
        machine("miner_active", t -> t instanceof TileEntityDigitalMiner ? (t.getActive() ? 1 : 0) : -1);
        Metrics.register(ID + ":upgrades", "minecraft:item/diamond", (tile, filter) -> {
            if (!(tile instanceof TileEntityMekanism)) return -1;
            TileEntityMekanism machine = (TileEntityMekanism) tile;
            if (!machine.supportsUpgrades()) return -1;
            int total = 0;
            for (Upgrade upgrade : Upgrade.values()) {
                int count = machine.getComponent().getUpgrades(upgrade);
                if (upgrade.getRawName().equals(filter)) return count;
                total += count;
            }
            return filter.isEmpty() ? total : -1;
        });
    }

    private static void machine(String name, java.util.function.ToLongFunction<TileEntityMekanism> probe) {
        Metrics.register(ID + ":" + name, "minecraft:item/redstone", (tile, filter) ->
                tile instanceof TileEntityMekanism && matches(tile, filter) ? probe.applyAsLong((TileEntityMekanism)tile) : -1);
    }

    // The 10.1 factory exposes progress publicly, but only activeStates records actual running lanes.
    private static final class LaneAccess {
        static final Field STATES = resolve();

        static Field resolve() {
            try {
                Field field = TileEntityFactory.class.getDeclaredField("activeStates");
                if (field.getType() != boolean[].class) return null;
                field.setAccessible(true);
                return field;
            } catch (ReflectiveOperationException | SecurityException ignored) {
                return null;
            }
        }
    }

    private static long factoryLanes(TileEntityMekanism tile) {
        if (!(tile instanceof TileEntityFactory) || LaneAccess.STATES == null) return -1;
        try {
            boolean[] active = (boolean[]) LaneAccess.STATES.get(tile);
            return active == null ? -1 : Measurements.activeLanes(active);
        } catch (IllegalAccessException ignored) {
            return -1;
        }
    }

    private static Object storage(TileEntity tile) {
        if (tile instanceof IMultiblock) {
            MultiblockData data = ((IMultiblock<?>)tile).getMultiblock();
            return data != null && data.isFormed() && data.inventoryID != null ? data : null;
        }
        // In 10.1 a cell holds its own energy, already included in a formed matrix.
        if (tile instanceof TileEntityInductionCell) return null;
        return tile instanceof TileEntityMekanism ? tile : null;
    }

    private static void matrix(String name, ToLongFunction<MatrixMultiblockData> read) {
        Metrics.register(ID + ":" + name, "minecraft:item/redstone", (tile, filter) -> {
            Object source = storage(tile);
            return source instanceof MatrixMultiblockData && matches(tile, filter)
                    ? read.applyAsLong((MatrixMultiblockData)source) : -1;
        }, LegacyMetrics::storage);
    }

    private static long energy(TileEntity tile, String filter) {
        Object source = storage(tile);
        if (source == null || !matches(tile, filter)) return -1;
        if (source instanceof MatrixMultiblockData) return ((MatrixMultiblockData)source).getEnergy().longValue();
        List<IEnergyContainer> containers = source instanceof MultiblockData
                ? ((MultiblockData)source).getEnergyContainers(null)
                : ((TileEntityMekanism)source).getEnergyContainers(null);
        if (containers.isEmpty()) return -1;
        FloatingLong total = FloatingLong.ZERO;
        for (IEnergyContainer container : containers) total = total.add(container.getEnergy());
        return total.longValue();
    }

    private static long chemical(TileEntity tile, String filter) {
        ResourceLocation id = ResourceLocation.tryParse(filter);
        Object source = storage(tile);
        if (source == null || id == null) return -1;
        MultiblockData data = source instanceof MultiblockData ? (MultiblockData)source : null;
        TileEntityMekanism machine = data == null ? (TileEntityMekanism)source : null;
        boolean gas = MekanismAPI.gasRegistry().containsKey(id);
        boolean infusion = MekanismAPI.infuseTypeRegistry().containsKey(id);
        boolean pigment = MekanismAPI.pigmentRegistry().containsKey(id);
        boolean slurry = MekanismAPI.slurryRegistry().containsKey(id);
        if ((gas ? 1 : 0) + (infusion ? 1 : 0) + (pigment ? 1 : 0) + (slurry ? 1 : 0) != 1) return -1;
        if (gas) return stock(MekanismAPI.gasRegistry().getValue(id),
                data == null ? machine.getGasTanks(null) : data.getGasTanks(null));
        if (infusion) return stock(MekanismAPI.infuseTypeRegistry().getValue(id),
                data == null ? machine.getInfusionTanks(null) : data.getInfusionTanks(null));
        if (pigment) return stock(MekanismAPI.pigmentRegistry().getValue(id),
                data == null ? machine.getPigmentTanks(null) : data.getPigmentTanks(null));
        return stock(MekanismAPI.slurryRegistry().getValue(id),
                data == null ? machine.getSlurryTanks(null) : data.getSlurryTanks(null));
    }

    private static long stock(Chemical<?> chemical, List<? extends IChemicalTank<?, ?>> tanks) {
        if (chemical == null || chemical.isEmptyType()) return -1;
        return Measurements.total(tanks, tank -> tank.getType() == chemical ? tank.getStored() : 0);
    }
}
