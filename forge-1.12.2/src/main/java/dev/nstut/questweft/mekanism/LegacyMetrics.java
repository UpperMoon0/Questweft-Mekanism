package dev.nstut.questweft.mekanism;

import com.feed_the_beast.ftbquests.quest.task.TaskType;
import dev.nstut.questweft.api.Metrics;
import dev.nstut.questweft.api.Objective;
import dev.nstut.questweft.api.Objective.Picker;
import dev.nstut.questweft.api.Objective.Problem;
import dev.nstut.questweft.api.Processing;
import java.util.function.ToLongFunction;
import mekanism.api.energy.IStrictEnergyStorage;
import mekanism.api.gas.*;
import mekanism.common.Upgrade;
import mekanism.common.config.MekanismConfig;
import mekanism.common.base.IActiveState;
import mekanism.common.base.IUpgradeTile;
import mekanism.common.content.matrix.SynchronizedMatrixData;
import mekanism.common.tile.*;
import mekanism.common.tile.transmitter.TileEntityTransmitter;
import mekanism.common.tile.component.TileComponentUpgrade;
import mekanism.common.tile.prefab.TileEntityMachine;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod(modid = LegacyMetrics.ID, name = "Questweft Mekanism", acceptedMinecraftVersions = "[1.12.2]",
        dependencies = "required-after:questweft@[0.0.1,);required-after:mekanism@[1.12.2-9.8.3.390,);required-after:ftbquests")
@Mod.EventBusSubscriber(modid = LegacyMetrics.ID)
public final class LegacyMetrics {
    static final String ID = "questweft_mekanism";
    private static final String POWER = "minecraft:items/redstone_dust";
    private static boolean generators;

    @SubscribeEvent
    public static void register(RegistryEvent.Register<TaskType> event) {
        generators = net.minecraftforge.fml.common.Loader.isModLoaded("mekanismgenerators");
        if (generators) GeneratorMetrics.register(event);
        TransportMetrics.register(event);
        Processing.register(event, ID + ":miner_output", "minecraft:items/diamond_pickaxe");
        Processing.register(event, ID + ":chemical_production", "minecraft:items/blaze_powder");
        Processing.register(event, ID + ":chemical_consumption", "minecraft:items/quartz");
        Processing.register(event, ID + ":infusion_consumption", "minecraft:items/redstone");
        Objective.register(ID + ":infusion_consumption", Picker.TEXT, "units", tile -> Problem.UNKNOWN);
        Objective.choices(ID + ":infusion_consumption", () -> {
            java.util.Map<String, String> options = new java.util.TreeMap<>();
            mekanism.api.infuse.InfuseRegistry.getInfuseMap().forEach((key, type) ->
                    options.put(type.name, type.getLocalizedName()));
            return options;
        });
        Processing.register(event, RecipeCommit.FACTORY, "minecraft:items/iron_ingot");
        Processing.register(event, RecipeCommit.MACHINE, "minecraft:items/iron_ingot");
        local(event, "machine_active", t -> t instanceof TileEntityMachine ? bit(((IActiveState)t).getActive()) : -1);
        local(event, "factory_usage", t -> t instanceof TileEntityFactory
                ? Quantities.whole(((TileEntityFactory)t).lastUsage) : -1);
        local(event, "factory_lanes", t -> t instanceof TileEntityFactory
                ? ((TileEntityFactory)t).progress.length : -1);
        local(event, "factory_active_lanes", t -> t instanceof LaneReading
                ? ((LaneReading)t).questweft$activeLanes() : -1);
        local(event, "factory_partial", t -> t instanceof TileEntityFactory
                ? Quantities.partial(((TileEntityFactory)t).progress) : -1);
        local(event, "miner_active", t -> t instanceof TileEntityDigitalMiner ? bit(((IActiveState)t).getActive()) : -1);
        local(event, "evaporation_formed", t -> t instanceof TileEntityThermalEvaporationController
                && ((IActiveState)t).getActive() ? 1 : -1);
        boiler(event, "boiler_formed", b -> 1);
        boiler(event, "boiler_heaters", b -> b.superheatingElements);
        boiler(event, "boiler_water", b -> b.waterStored == null ? 0 : b.waterStored.amount);
        boiler(event, "boiler_steam", b -> b.steamStored == null ? 0 : b.steamStored.amount);
        Objective.register(ID + ":boiler_rate", Picker.BLOCK, "", tile -> Problem.UNKNOWN);
        BlockFilters.register("boiler_rate");
        Metrics.register(event, ID + ":boiler_rate", "minecraft:items/bucket_water", (tile, filter) -> {
            if (!(tile instanceof TileEntityBoilerCasing) || !matches(tile, filter)) return -1;
            TileEntityBoilerCasing boiler = (TileEntityBoilerCasing)tile;
            return boiler.structure == null ? -1 : boiler.structure.lastBoilRate;
        }, tile -> tile instanceof TileEntityBoilerCasing ? ((TileEntityBoilerCasing)tile).structure : null);
        local(event, "evaporation_height", t -> t instanceof TileEntityThermalEvaporationController
                && ((IActiveState)t).getActive() ? ((TileEntityThermalEvaporationController)t).height : -1);
        local(event, "evaporation_output", t -> t instanceof TileEntityThermalEvaporationController
                && ((IActiveState)t).getActive() ? ((TileEntityThermalEvaporationController)t).outputTank.getFluidAmount() : -1);
        local(event, "energy_joules", LegacyMetrics::localEnergy);
        Metrics.register(event, ID + ":energy_stored", POWER, LegacyMetrics::energy, LegacyMetrics::stockIdentity);
        Metrics.register(event, ID + ":chemical_stock", "minecraft:items/bucket_empty", LegacyMetrics::chemical, LegacyMetrics::stockIdentity);
        Metrics.register(event, ID + ":upgrades", "minecraft:items/diamond", LegacyMetrics::upgrades);
        Metrics.register(event, ID + ":gas_stored", "minecraft:items/bucket_empty", LegacyMetrics::gas);
        for (String name : new String[]{"gas_stored", "chemical_stock"}) {
            Objective.register(ID + ":" + name, Picker.TEXT, "mB", tile -> Problem.UNKNOWN);
            Objective.choices(ID + ":" + name, LegacyMetrics::gases);
        }
        matrix(event, "matrix_formed", data -> 1);
        Objective.flag(ID + ":matrix_formed");
        Objective.flag(ID + ":machine_active");
        Objective.flag(ID + ":miner_active");
        Objective.flag(ID + ":boiler_formed");
        matrix(event, "matrix_capacity", data -> Quantities.whole(data.getStorageCap()));
        matrix(event, "matrix_storage", data -> Quantities.whole(data.getStorageCap()));
        matrix(event, "matrix_energy", data -> Quantities.whole(data.getEnergyPostQueue()));
        matrix(event, "matrix_input", data -> Quantities.whole(data.getLastInput()));
        matrix(event, "matrix_output", data -> Quantities.whole(data.getLastOutput()));
        matrix(event, "matrix_transfer", data -> Quantities.whole(data.getTransferCap()));
        matrix(event, "matrix_capacity_fe", data -> Quantities.forgeCapacity(data.getStorageCap(),
                MekanismConfig.current().general.TO_FORGE.val(), MekanismConfig.current().general.blacklistForge.val()));
        matrix(event, "matrix_cells", SynchronizedMatrixData::getCellCount);
        matrix(event, "matrix_providers", SynchronizedMatrixData::getProviderCount);
    }

    private static java.util.Map<String, String> gases() {
        java.util.Map<String, String> options = new java.util.TreeMap<>();
        for (Gas gas : GasRegistry.getRegisteredGasses()) {
            if (GasRegistry.getGas(gas.getName()) == gas) options.put(gas.getName(), gas.getLocalizedName());
        }
        return options;
    }

    private static long bit(boolean value) { return value ? 1 : 0; }

    private static boolean matches(TileEntity tile, String filter) {
        return filter.isEmpty() || filter.equals(String.valueOf(tile.getBlockType().getRegistryName()));
    }

    private static void local(RegistryEvent.Register<TaskType> event, String name, ToLongFunction<TileEntity> read) {
        Objective.register(ID + ":" + name, Picker.BLOCK, name.endsWith("lanes") ? "lanes"
                : name.endsWith("active") ? "active" : name.equals("energy_joules") ? "J" : "",
                tile -> tile instanceof TileEntityThermalEvaporationController && !((IActiveState) tile).getActive() && name.startsWith("evaporation_")
                        ? Problem.STRUCTURE : Problem.UNKNOWN);
        // Energy also accepts third-party IStrictEnergyStorage tiles.
        if (!name.equals("energy_joules")) BlockFilters.register(name);
        Metrics.register(event, ID + ":" + name, POWER, (tile, filter) -> matches(tile, filter) ? read.applyAsLong(tile) : -1);
    }

    private static SynchronizedMatrixData structure(TileEntity tile) {
        return tile instanceof TileEntityInductionCasing ? ((TileEntityInductionCasing)tile).structure : null;
    }

    private static void boiler(RegistryEvent.Register<TaskType> event, String name,
                               ToLongFunction<mekanism.common.content.boiler.SynchronizedBoilerData> read) {
        Objective.register(ID + ":" + name, Picker.NONE, name.equals("boiler_water") ? "mB" : "",
                tile -> tile instanceof TileEntityBoilerCasing && ((TileEntityBoilerCasing) tile).structure == null
                        ? Problem.STRUCTURE : Problem.FILTER);
        Metrics.register(event, ID + ":" + name, "minecraft:items/bucket_water", (tile, filter) -> {
            if (!(tile instanceof TileEntityBoilerCasing) || !filter.isEmpty()) return -1;
            TileEntityBoilerCasing part = (TileEntityBoilerCasing) tile;
            return part.structure == null ? -1 : read.applyAsLong(part.structure);
        }, tile -> tile instanceof TileEntityBoilerCasing ? ((TileEntityBoilerCasing) tile).structure : null);
    }

    private static void matrix(RegistryEvent.Register<TaskType> event, String name, ToLongFunction<SynchronizedMatrixData> read) {
        Objective.register(ID + ":" + name, Picker.BLOCK, name.equals("matrix_energy") ? "J" : "",
                tile -> tile instanceof TileEntityInductionCasing && structure(tile) == null
                        ? Problem.STRUCTURE : Problem.FILTER);
        BlockFilters.register(name);
        Metrics.register(event, ID + ":" + name, "minecraft:blocks/redstone_block", (tile, filter) -> {
            SynchronizedMatrixData data = structure(tile);
            return data == null || !matches(tile, filter) ? -1 : read.applyAsLong(data);
        }, LegacyMetrics::structure);
    }

    private static long upgrades(TileEntity tile, String filter) {
        if (!(tile instanceof IUpgradeTile)) return -1;
        TileComponentUpgrade component = ((IUpgradeTile)tile).getComponent();
        if (component == null) return -1;
        long total = 0;
        for (Upgrade type : component.getSupportedTypes()) {
            if (filter.equalsIgnoreCase(type.name())) return component.getUpgrades(type);
            total += component.getUpgrades(type);
        }
        return filter.isEmpty() ? total : -1;
    }

    // 9.8 exposes network buffers from transmitters and frequency storage from
    // entangloporters. Neither represents a local machine stock.
    static boolean localStock(Class<?> type) {
        return !(generators && GeneratorMetrics.shared(type))
                && !TileEntityTransmitter.class.isAssignableFrom(type)
                && !TileEntityQuantumEntangloporter.class.isAssignableFrom(type);
    }

    private static Object stockIdentity(TileEntity tile) {
        if (tile instanceof TileEntityQuantumEntangloporter) {
            mekanism.common.content.entangloporter.InventoryFrequency frequency =
                    ((TileEntityQuantumEntangloporter)tile).frequency;
            return frequency == null || !frequency.valid ? null : frequency;
        }
        if (tile instanceof TileEntityInductionCasing) return structure(tile);
        return tile;
    }

    private static long localEnergy(TileEntity tile) {
        return localStock(tile.getClass()) && tile instanceof IStrictEnergyStorage
                && !(tile instanceof TileEntityInductionCasing) && !(tile instanceof TileEntityInductionCell)
                ? Quantities.whole(((IStrictEnergyStorage)tile).getEnergy()) : -1;
    }

    private static long energy(TileEntity tile, String filter) {
        if (!matches(tile, filter)) return -1;
        Object source = stockIdentity(tile);
        if (source == null) return -1;
        if (source instanceof SynchronizedMatrixData)
            return Quantities.whole(((SynchronizedMatrixData)source).getEnergyPostQueue());
        if (tile instanceof TileEntityQuantumEntangloporter)
            return Quantities.whole(((IStrictEnergyStorage)tile).getEnergy());
        return localEnergy(tile);
    }

    private static long chemical(TileEntity tile, String filter) {
        if (filter.isEmpty() || stockIdentity(tile) == null) return -1;
        if (tile instanceof TileEntityQuantumEntangloporter)
            return gasTanks((IGasHandler)tile, filter);
        return gas(tile, filter);
    }

    private static long gas(TileEntity tile, String filter) {
        if (!localStock(tile.getClass()) || !(tile instanceof IGasHandler)) return -1;
        return gasTanks((IGasHandler)tile, filter);
    }

    private static long gasTanks(IGasHandler tile, String filter) {
        Gas wanted = filter.isEmpty() ? null : GasRegistry.getGas(filter);
        if (!filter.isEmpty() && wanted == null) return -1;
        GasTankInfo[] tanks = tile.getTankInfo();
        if (tanks.length == 0) return -1;
        long amount = 0;
        for (GasTankInfo tank : tanks) {
            GasStack stack = tank.getGas();
            if (stack != null && (wanted == null || wanted == stack.getGas())) amount += tank.getStored();
        }
        return amount;
    }
}
