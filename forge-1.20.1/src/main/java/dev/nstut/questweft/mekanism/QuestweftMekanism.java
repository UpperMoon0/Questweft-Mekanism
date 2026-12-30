package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.api.Metrics;
import dev.nstut.questweft.api.Metrics.Failure;
import dev.nstut.questweft.api.Processing;
import java.util.List;
import java.util.function.ToLongFunction;
import mekanism.api.MekanismAPI;
import mekanism.api.Upgrade;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.energy.IEnergyConversionHelper;
import mekanism.common.content.boiler.BoilerMultiblockData;
import mekanism.common.content.evaporation.EvaporationMultiblockData;
import mekanism.common.content.matrix.MatrixMultiblockData;
import mekanism.common.content.qio.IQIOFrequencyHolder;
import mekanism.common.content.qio.QIOFrequency;
import mekanism.common.content.sps.SPSMultiblockData;
import mekanism.common.lib.multiblock.IInternalMultiblock;
import mekanism.common.lib.multiblock.IMultiblock;
import mekanism.common.lib.multiblock.MultiblockData;
import mekanism.common.tile.base.TileEntityMekanism;
import mekanism.common.tile.TileEntityQuantumEntangloporter;
import mekanism.common.tile.factory.TileEntityFactory;
import mekanism.common.tile.machine.TileEntityDigitalMiner;
import dev.nstut.questweft.mekanism.mixin.FactoryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

@Mod(QuestweftMekanism.ID)
public final class QuestweftMekanism {
    static final String ID = "questweft_mekanism";
    private static final String FACTORY = "minecraft:item/iron_ingot";
    private static final String POWER = "minecraft:item/redstone";
    private static final String STORAGE = "minecraft:item/ender_pearl";

    public QuestweftMekanism() {
        IEventBus bus = net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get().getModEventBus();
        bus.addListener(this::setup);
    }

    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ProviderRules.register();
            TransportMetrics.register();
            Processing.register(FactoryOperation.TASK, FACTORY);
            Processing.registerUnits(ID + ":factory_output", FACTORY);
            Processing.registerUnits(ID + ":machine_output", FACTORY);
            Processing.registerUnits(ID + ":transporter_delivery", FACTORY);
            Processing.registerUnits(ID + ":qio_import", FACTORY);
            Processing.registerUnits(ID + ":qio_export", FACTORY);
            Processing.registerUnits(ID + ":miner_output", FACTORY);
            ChemicalEvents.register();
            Processing.register(FactoryOperation.MACHINE_TASK, FACTORY);
            register("machine_active", FACTORY, (tile, filter) ->
                    tile instanceof TileEntityMekanism machine && machine.isActivatable() && matches(tile, filter)
                            ? flag(machine.getActive()) : -1);
            register("upgrades", "minecraft:item/diamond", QuestweftMekanism::upgrades);
            register("factory_lanes", FACTORY, QuestweftMekanism::factoryLanes);
            register("factory_usage", POWER, (tile, filter) ->
                    tile instanceof TileEntityFactory<?> factory && matches(tile, filter) ? factory.getLastUsage().longValue() : -1);
            register("energy_input", POWER, (tile, filter) ->
                    tile instanceof TileEntityMekanism machine && matches(tile, filter)
                            && !machine.getEnergyContainers(null).isEmpty() ? machine.getInputRate().longValue() : -1);
            register("energy_input_fe", POWER, (tile, filter) ->
                    tile instanceof TileEntityMekanism machine && matches(tile, filter)
                            && !machine.getEnergyContainers(null).isEmpty() ? forgeEnergy(machine.getInputRate()) : -1);
            register("miner_active", "minecraft:item/diamond_pickaxe", (tile, filter) ->
                    tile instanceof TileEntityDigitalMiner miner && filter.isEmpty() ? flag(miner.getActive()) : -1);
            Metrics.register(ID + ":chemical_stock", "minecraft:item/glass_bottle",
                    QuestweftMekanism::chemicalStock, QuestweftMekanism::stockIdentity);
            Metrics.register(ID + ":energy_stored", POWER,
                    QuestweftMekanism::energyStored, QuestweftMekanism::stockIdentity);
            Metrics.register(ID + ":qio_stock", STORAGE,
                    QuestweftMekanism::qioStock, QuestweftMekanism::frequency);
            qio("qio_capacity", QIOFrequency::getTotalItemCountCapacity);
            qio("qio_types", frequency -> frequency.getTotalItemTypes(false));
            qio("qio_drives", frequency -> frequency.getAllDrives().size());
            qio("qio_type_capacity", QIOFrequency::getTotalItemTypeCapacity);

            structure("matrix_formed", POWER, MatrixMultiblockData.class, matrix -> 1);
            structure("matrix_capacity", POWER, MatrixMultiblockData.class, matrix -> matrix.getStorageCap().longValue());
            structure("matrix_capacity_fe", POWER, MatrixMultiblockData.class, matrix -> forgeEnergy(matrix.getStorageCap()));
            structure("matrix_energy_fe", POWER, MatrixMultiblockData.class, matrix -> forgeEnergy(matrix.getEnergy()));
            structure("matrix_cells", POWER, MatrixMultiblockData.class, MatrixMultiblockData::getCellCount);
            structure("matrix_providers", POWER, MatrixMultiblockData.class, MatrixMultiblockData::getProviderCount);
            structure("matrix_transfer", POWER, MatrixMultiblockData.class, matrix -> matrix.getTransferCap().longValue());
            structure("matrix_energy", POWER, MatrixMultiblockData.class, matrix -> matrix.getEnergy().longValue());
            structure("evaporation_height", "minecraft:item/bucket", EvaporationMultiblockData.class, EvaporationMultiblockData::height);
            structure("evaporation_output", "minecraft:item/bucket", EvaporationMultiblockData.class, plant -> plant.outputTank.getFluidAmount());
            structure("matrix_input", POWER, MatrixMultiblockData.class, matrix -> matrix.getLastInput().longValue());
            structure("matrix_output", POWER, MatrixMultiblockData.class, matrix -> matrix.getLastOutput().longValue());
            structure("boiler_formed", "minecraft:item/water_bucket", BoilerMultiblockData.class, b -> 1);
            structure("boiler_heaters", "minecraft:item/water_bucket", BoilerMultiblockData.class, b -> b.superheatingElements);
            structure("boiler_water", "minecraft:item/water_bucket", BoilerMultiblockData.class, b -> b.waterTank.getFluidAmount());
            structure("boiler_steam", "minecraft:item/water_bucket", BoilerMultiblockData.class, b -> b.steamTank.getStored());
            structure("boiler_rate", "minecraft:item/water_bucket", BoilerMultiblockData.class, boiler -> boiler.lastBoilRate);
            structure("evaporation_formed", "minecraft:item/bucket", EvaporationMultiblockData.class, plant -> 1);
            structure("sps_formed", "minecraft:item/nether_star", SPSMultiblockData.class, s -> 1);
            structure("sps_energy", POWER, SPSMultiblockData.class, sps -> sps.lastReceivedEnergy.longValue());
            structure("sps_antimatter", "minecraft:item/nether_star", SPSMultiblockData.class, sps -> sps.outputTank.getStored());
            spsRate("sps_production", true);
            spsRate("sps_consumption", false);

            if (ModList.get().isLoaded("mekanismgenerators")) GeneratorMetrics.registerAll();
        });
    }

    static long flag(boolean value) {
        return value ? 1 : 0;
    }

    private static boolean matches(BlockEntity tile, String filter) {
        return filter.isEmpty() || BuiltInRegistries.BLOCK.getKey(tile.getBlockState().getBlock()).toString().equals(filter);
    }

    private static void register(String name, String icon, Metrics.Probe probe) {
        Metrics.register(ID + ":" + name, icon, probe);
    }

    private static MultiblockData formed(BlockEntity tile) {
        MultiblockData data;
        if (tile instanceof IMultiblock<?> part) data = part.getMultiblock();
        else if (tile instanceof IInternalMultiblock inside) data = inside.getMultiblock();
        else return null;
        return data != null && data.isFormed() && data.inventoryID != null ? data : Metrics.absent(Failure.STRUCTURE);
    }

    // A matrix's cell, port and casing all expose the same energy. Never cache a reference
    // across ticks, since Mekanism replaces the live structure when it reforms.
    // Read through the selected endpoint, but count a live inventory frequency only once.
    private static Object stockIdentity(BlockEntity tile) {
        if (!(tile instanceof TileEntityQuantumEntangloporter)) return storageIdentity(tile);
        TileEntityQuantumEntangloporter port = (TileEntityQuantumEntangloporter) tile;
        return Measurements.liveFrequency(port.hasFrequency(), port.getFreq());
    }

    private static Object storageIdentity(BlockEntity tile) {
        if (tile instanceof IMultiblock<?> || tile instanceof IInternalMultiblock) return formed(tile);
        return tile;
    }

    private static void spsRate(String name, boolean production) {
        Metrics.register(ID + ":" + name, "minecraft:item/nether_star", (tile, filter) -> {
            Object data = formed(tile);
            if (!(data instanceof SPSMultiblockData) || tile.getLevel() == null) return -1;
            if (!filter.isEmpty()) return Metrics.unavailable(Failure.FILTER);
            return ((SpsWindow.Source)data).questweft$window().read(tile.getLevel().getGameTime(), production);
        }, QuestweftMekanism::formed);
    }

    static <T extends MultiblockData> void structure(String name, String icon, Class<T> type, ToLongFunction<T> measure) {
        Metrics.register(ID + ":" + name, icon, (tile, filter) -> {
            MultiblockData data = formed(tile);
            if (!type.isInstance(data)) return -1;
            return filter.isEmpty() ? measure.applyAsLong(type.cast(data)) : Metrics.unavailable(Failure.FILTER);
        }, QuestweftMekanism::formed);
    }

    static long forgeEnergy(mekanism.api.math.FloatingLong joules) {
        var conversion = IEnergyConversionHelper.INSTANCE.feConversion();
        return conversion.isEnabled() ? conversion.convertToAsLong(joules) : -1;
    }

    static long factoryLanes(BlockEntity tile, String filter) {
        if (!(tile instanceof TileEntityFactory<?> factory) || !matches(tile, filter)) return -1;
        return Measurements.activeLanes(((FactoryAccess) factory).questweft$activeStates());
    }

    private static long upgrades(BlockEntity tile, String filter) {
        if (!(tile instanceof TileEntityMekanism machine) || !machine.supportsUpgrades()) return -1;
        long total = 0;
        for (Upgrade type : machine.getSupportedUpgrade()) {
            if (type.getRawName().equals(filter)) return machine.getComponent().getUpgrades(type);
            total += machine.getComponent().getUpgrades(type);
        }
        return filter.isEmpty() ? total : Metrics.unavailable(Failure.FILTER);
    }

    static long chemicalStock(BlockEntity tile, String filter) {
        int slash = filter.indexOf('/');
        boolean typed = slash > 0 && slash < filter.indexOf(':');
        String family = typed ? filter.substring(0, slash) : "";
        ResourceLocation id = ResourceLocation.tryParse(typed ? filter.substring(slash + 1) : filter);
        if (id == null || family.isEmpty() && ChemicalFilters.matches(id) != 1)
            return Metrics.unavailable(Failure.FILTER);
        Object storage = storageIdentity(tile);
        MultiblockData data = storage instanceof MultiblockData structure ? structure : null;
        TileEntityMekanism machine = storage instanceof TileEntityMekanism device ? device : null;
        if (data == null && machine == null) return -1;
        long amount = -1;
        // Legacy chemical registries are separate. Ambiguous IDs cannot be attributed.
        if ((family.isEmpty() || family.equals("gas")) && MekanismAPI.gasRegistry().containsKey(id)) {
            var chemical = MekanismAPI.gasRegistry().getValue(id);
            if (chemical == null || chemical.isEmptyType()) return Metrics.unavailable(Failure.FILTER);
            var tanks = data == null ? machine.getGasTanks(null) : data.getGasTanks(null);
            amount = Measurements.total(tanks, tank -> tank.getStack().getType() == chemical ? tank.getStored() : 0);
        }
        if ((family.isEmpty() || family.equals("infusion")) && MekanismAPI.infuseTypeRegistry().containsKey(id)) {
            var chemical = MekanismAPI.infuseTypeRegistry().getValue(id);
            if (chemical == null || chemical.isEmptyType()) return Metrics.unavailable(Failure.FILTER);
            var tanks = data == null ? machine.getInfusionTanks(null) : data.getInfusionTanks(null);
            amount = Measurements.total(tanks, tank -> tank.getStack().getType() == chemical ? tank.getStored() : 0);
        }
        if ((family.isEmpty() || family.equals("pigment")) && MekanismAPI.pigmentRegistry().containsKey(id)) {
            var chemical = MekanismAPI.pigmentRegistry().getValue(id);
            if (chemical == null || chemical.isEmptyType()) return Metrics.unavailable(Failure.FILTER);
            var tanks = data == null ? machine.getPigmentTanks(null) : data.getPigmentTanks(null);
            amount = Measurements.total(tanks, tank -> tank.getStack().getType() == chemical ? tank.getStored() : 0);
        }
        if ((family.isEmpty() || family.equals("slurry")) && MekanismAPI.slurryRegistry().containsKey(id)) {
            var chemical = MekanismAPI.slurryRegistry().getValue(id);
            if (chemical == null || chemical.isEmptyType()) return Metrics.unavailable(Failure.FILTER);
            var tanks = data == null ? machine.getSlurryTanks(null) : data.getSlurryTanks(null);
            amount = Measurements.total(tanks, tank -> tank.getStack().getType() == chemical ? tank.getStored() : 0);
        }
        return amount < 0 ? Metrics.unavailable(Failure.FILTER) : amount;
    }

    static long energyStored(BlockEntity tile, String filter) {
        if (!matches(tile, filter)) return -1;
        Object storage = storageIdentity(tile);
        if (storage instanceof MatrixMultiblockData matrix) return matrix.getEnergy().longValue();
        if (storage instanceof MultiblockData data) {
            return Measurements.total(data.getEnergyContainers(null), c -> c.getEnergy().longValue());
        }
        if (!(storage instanceof TileEntityMekanism machine)) return -1;
        return Measurements.total(machine.getEnergyContainers(null), c -> c.getEnergy().longValue());
    }

    private static void qio(String name, ToLongFunction<QIOFrequency> read) {
        Metrics.register(ID + ":" + name, "minecraft:item/ender_pearl", (tile, filter) -> {
            QIOFrequency current = frequency(tile);
            if (current == null) return -1;
            return filter.isEmpty() ? read.applyAsLong(current) : Metrics.unavailable(Failure.FILTER);
        }, QuestweftMekanism::frequency);
    }

    private static QIOFrequency frequency(BlockEntity tile) {
        if (!(tile instanceof IQIOFrequencyHolder holder)) return null;
        QIOFrequency frequency = holder.getQIOFrequency();
        return frequency != null && frequency.isValid() && !frequency.isRemoved() ? frequency : Metrics.absent(Failure.NETWORK);
    }

    private static long qioStock(BlockEntity tile, String filter) {
        QIOFrequency qio = frequency(tile);
        if (qio == null) return -1;
        if (filter.isEmpty()) return qio.getTotalItemCount();
        ResourceLocation id = ResourceLocation.tryParse(filter);
        if (id == null) return Metrics.unavailable(Failure.FILTER);
        Item item = BuiltInRegistries.ITEM.get(id);
        return item == Items.AIR ? Metrics.unavailable(Failure.FILTER) : qio.getStored(item.getDefaultInstance());
    }
}
