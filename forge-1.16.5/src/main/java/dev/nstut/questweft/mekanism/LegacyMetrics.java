package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.api.Metrics;
import dev.nstut.questweft.api.EditorRules;
import dev.nstut.questweft.api.Metrics.Failure;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.registry.Registry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import mekanism.common.tile.base.TileEntityMekanism;
import mekanism.common.tile.TileEntityQuantumEntangloporter;
import mekanism.common.content.entangloporter.InventoryFrequency;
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
import dev.nstut.questweft.api.Processing;
import dev.nstut.questweft.mekanism.mixin.FactoryAccess;
import mekanism.common.config.MekanismConfig;
import mekanism.common.content.boiler.BoilerMultiblockData;
import mekanism.common.content.evaporation.EvaporationMultiblockData;
import mekanism.common.content.qio.IQIOFrequencyHolder;
import mekanism.common.content.qio.QIOFrequency;
import mekanism.common.content.sps.SPSMultiblockData;
import mekanism.common.lib.frequency.FrequencyType;
import mekanism.common.lib.inventory.HashedItem;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraftforge.fml.ModList;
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
        ProviderRules.register();
        TransportMetrics.register();
        Processing.register(FactoryOperation.TASK, "minecraft:item/iron_ingot");
        ChemicalEvents.register();
        Processing.register(FactoryOperation.MACHINE_TASK, "minecraft:item/iron_ingot");
        Metrics.register(ID + ":qio_stock", "minecraft:item/ender_pearl", LegacyMetrics::qioStock, LegacyMetrics::frequency);
        qio("qio_capacity", QIOFrequency::getTotalItemCountCapacity);
        qio("qio_types", frequency -> frequency.getTotalItemTypes(false));
        qio("qio_drives", frequency -> frequency.getAllDrives().size());
        qio("qio_type_capacity", QIOFrequency::getTotalItemTypeCapacity);
        matrix("matrix_capacity_fe", data -> MekanismConfig.general.blacklistForge.get() ? -1
                : data.getStorageCap().multiply(MekanismConfig.general.TO_FORGE.get()).longValue());
        structure("boiler_formed", "minecraft:item/water_bucket", BoilerMultiblockData.class, b -> 1);
        structure("boiler_heaters", "minecraft:item/water_bucket", BoilerMultiblockData.class, b -> b.superheatingElements);
        structure("boiler_water", "minecraft:item/water_bucket", BoilerMultiblockData.class, b -> b.waterTank.getFluidAmount());
        structure("boiler_steam", "minecraft:item/water_bucket", BoilerMultiblockData.class, b -> b.steamTank.getStored());
        structure("boiler_rate", "minecraft:item/water_bucket", BoilerMultiblockData.class, boiler -> boiler.lastBoilRate);
        structure("evaporation_formed", "minecraft:item/bucket", EvaporationMultiblockData.class, plant -> 1);
        structure("sps_formed", "minecraft:item/nether_star", SPSMultiblockData.class, s -> 1);
        structure("sps_energy", "minecraft:item/redstone", SPSMultiblockData.class, sps -> sps.lastReceivedEnergy.longValue());
        structure("sps_antimatter", "minecraft:item/nether_star", SPSMultiblockData.class, sps -> sps.outputTank.getStored());
        spsRate("sps_production", true);
        spsRate("sps_consumption", false);
        if (ModList.get().isLoaded("mekanismgenerators")) GeneratorMetrics.registerAll();
        machine("factory_lanes", LegacyMetrics::factoryLanes);
        Metrics.register(ID + ":chemical_stock", "minecraft:item/glass_bottle", LegacyMetrics::chemical,
                LegacyMetrics::stockIdentity, new Metrics.Policy() {
                    @Override public String filterLabel() { return "questweft_mekanism.editor.chemical"; }
                    @Override public String problem(String filter) {
                        return resolveChemical(filter) == null ? "questweft_mekanism.editor.unknown_chemical" : "";
                    }
                });
        Metrics.register(ID + ":energy_stored", "minecraft:item/redstone", LegacyMetrics::energy, LegacyMetrics::stockIdentity);
        matrix("matrix_formed", data -> 1);
        matrix("matrix_capacity", data -> data.getStorageCap().longValue());
        matrix("matrix_transfer", matrix -> matrix.getTransferCap().longValue());
        matrix("matrix_energy", matrix -> matrix.getEnergy().longValue());
        structure("evaporation_height", "minecraft:item/bucket", EvaporationMultiblockData.class, EvaporationMultiblockData::height);
        structure("evaporation_output", "minecraft:item/bucket", EvaporationMultiblockData.class, plant -> plant.outputTank.getFluidAmount());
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
            return filter.isEmpty() ? total : Metrics.unavailable(Failure.FILTER);
        });
    }

    private static void machine(String name, java.util.function.ToLongFunction<TileEntityMekanism> probe) {
        Metrics.register(ID + ":" + name, "minecraft:item/redstone", (tile, filter) ->
                tile instanceof TileEntityMekanism && matches(tile, filter) ? probe.applyAsLong((TileEntityMekanism)tile) : -1);
    }

    private static void spsRate(String name, boolean production) {
        EditorRules.noFilter(ID + ":" + name);
        Metrics.register(ID + ":" + name, "minecraft:item/nether_star", (tile, filter) -> {
            Object data = storage(tile);
            if (!(data instanceof SPSMultiblockData) || tile.getLevel() == null) return -1;
            if (!filter.isEmpty()) return Metrics.unavailable(Failure.FILTER);
            return ((SpsWindow.Source)data).questweft$window().read(tile.getLevel().getGameTime(), production);
        }, LegacyMetrics::storage);
    }

    static <T extends MultiblockData> void structure(String name, String icon, Class<T> type, ToLongFunction<T> read) {
        EditorRules.noFilter(ID + ":" + name);
        Metrics.register(ID + ":" + name, icon, (tile, filter) -> {
            Object source = storage(tile);
            if (!type.isInstance(source)) return -1;
            return filter.isEmpty() ? read.applyAsLong(type.cast(source)) : Metrics.unavailable(Failure.FILTER);
        }, LegacyMetrics::storage);
    }

    private static void qio(String name, ToLongFunction<QIOFrequency> read) {
        EditorRules.noFilter(ID + ":" + name);
        Metrics.register(ID + ":" + name, "minecraft:item/ender_pearl", (tile, filter) -> {
            QIOFrequency current = frequency(tile);
            if (current == null) return -1;
            return filter.isEmpty() ? read.applyAsLong(current) : Metrics.unavailable(Failure.FILTER);
        }, LegacyMetrics::frequency);
    }

    private static QIOFrequency frequency(TileEntity tile) {
        if (!(tile instanceof IQIOFrequencyHolder)) return null;
        QIOFrequency qio = ((IQIOFrequencyHolder)tile).getQIOFrequency();
        if (qio == null || !qio.isValid() || (!qio.isPublic() && qio.getOwner() == null)) return Metrics.absent(Failure.NETWORK);
        // In 10.1 removal does not flip isValid. Require the current manager entry.
        return FrequencyType.QIO.getFrequencyManager(qio).getFrequency(qio.getKey()) == qio ? qio : Metrics.absent(Failure.NETWORK);
    }

    private static long qioStock(TileEntity tile, String filter) {
        QIOFrequency qio = frequency(tile);
        if (qio == null) return -1;
        if (filter.isEmpty()) return qio.getTotalItemCount();
        ResourceLocation id = ResourceLocation.tryParse(filter);
        if (id == null) return Metrics.unavailable(Failure.FILTER);
        Item item = Registry.ITEM.get(id);
        return item == Items.AIR ? Metrics.unavailable(Failure.FILTER) : qio.getStored(HashedItem.raw(item.getDefaultInstance()));
    }

    private static long factoryLanes(TileEntityMekanism tile) {
        return tile instanceof TileEntityFactory
                ? Measurements.activeLanes(((FactoryAccess)tile).questweft$activeStates()) : -1;
    }

    // Read through the selected endpoint, but count a live inventory frequency only once.
    private static Object stockIdentity(TileEntity tile) {
        if (!(tile instanceof TileEntityQuantumEntangloporter)) return storage(tile);
        TileEntityQuantumEntangloporter port = (TileEntityQuantumEntangloporter) tile;
        InventoryFrequency freq = port.getFreq();
        if (freq == null || (!freq.isPublic() && freq.getOwner() == null)) return Metrics.absent(Failure.NETWORK);
        return Measurements.liveFrequency(port.hasFrequency()
                && FrequencyType.INVENTORY.getFrequencyManager(freq).getFrequency(freq.getKey()) == freq, freq);
    }

    private static Object storage(TileEntity tile) {
        if (tile instanceof IMultiblock) {
            MultiblockData data = ((IMultiblock<?>)tile).getMultiblock();
            return data != null && data.isFormed() && data.inventoryID != null ? data : Metrics.absent(Failure.STRUCTURE);
        }
        // In 10.1 a cell holds its own energy, already included in a formed matrix.
        if (tile instanceof TileEntityInductionCell) return null;
        return tile instanceof TileEntityMekanism ? tile : null;
    }

    private static void matrix(String name, ToLongFunction<MatrixMultiblockData> read) {
        ProviderRules.matrix(name);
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

    private static Chemical<?> resolveChemical(String filter) {
        ResourceLocation id = ResourceLocation.tryParse(filter);
        if (id == null || !id.toString().equals(filter)) return null;
        boolean gas = MekanismAPI.gasRegistry().containsKey(id);
        boolean infusion = MekanismAPI.infuseTypeRegistry().containsKey(id);
        boolean pigment = MekanismAPI.pigmentRegistry().containsKey(id);
        boolean slurry = MekanismAPI.slurryRegistry().containsKey(id);
        if ((gas ? 1 : 0) + (infusion ? 1 : 0) + (pigment ? 1 : 0) + (slurry ? 1 : 0) != 1) return null;
        Chemical<?> chemical = gas ? MekanismAPI.gasRegistry().getValue(id)
                : infusion ? MekanismAPI.infuseTypeRegistry().getValue(id)
                : pigment ? MekanismAPI.pigmentRegistry().getValue(id)
                : MekanismAPI.slurryRegistry().getValue(id);
        return chemical == null || chemical.isEmptyType() ? null : chemical;
    }

    private static long chemical(TileEntity tile, String filter) {
        Object source = storage(tile);
        if (source == null) return -1;
        Chemical<?> chemical = resolveChemical(filter);
        if (chemical == null) return Metrics.unavailable(Failure.FILTER);
        MultiblockData data = source instanceof MultiblockData ? (MultiblockData)source : null;
        TileEntityMekanism machine = data == null ? (TileEntityMekanism)source : null;
        if (chemical instanceof mekanism.api.chemical.gas.Gas)
            return stock(chemical, data == null ? machine.getGasTanks(null) : data.getGasTanks(null));
        if (chemical instanceof mekanism.api.chemical.infuse.InfuseType)
            return stock(chemical, data == null ? machine.getInfusionTanks(null) : data.getInfusionTanks(null));
        if (chemical instanceof mekanism.api.chemical.pigment.Pigment)
            return stock(chemical, data == null ? machine.getPigmentTanks(null) : data.getPigmentTanks(null));
        return stock(chemical, data == null ? machine.getSlurryTanks(null) : data.getSlurryTanks(null));
    }

    private static long stock(Chemical<?> chemical, List<? extends IChemicalTank<?, ?>> tanks) {
        if (chemical == null || chemical.isEmptyType()) return Metrics.unavailable(Failure.FILTER);
        return Measurements.total(tanks, tank -> tank.getType() == chemical ? tank.getStored() : 0);
    }
}
