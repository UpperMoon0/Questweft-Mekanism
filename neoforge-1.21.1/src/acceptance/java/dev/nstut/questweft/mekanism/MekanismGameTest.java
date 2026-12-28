package dev.nstut.questweft.mekanism;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import dev.nstut.questweft.api.Metrics;
import mekanism.api.security.SecurityMode;
import mekanism.common.lib.frequency.Frequency.FrequencyIdentity;
import mekanism.common.lib.frequency.FrequencyType;
import mekanism.common.tile.qio.TileEntityQIODriveArray;
import mekanism.common.tile.TileEntityQuantumEntangloporter;
import mekanism.common.tile.multiblock.TileEntityInductionCasing;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import mekanism.common.content.blocktype.FactoryType;
import mekanism.common.inventory.slot.FactoryInputInventorySlot;
import mekanism.common.registries.MekanismBlocks;
import mekanism.common.registries.MekanismChemicals;
import mekanism.common.tile.TileEntityChemicalTank;
import mekanism.common.tier.FactoryTier;
import mekanism.common.tile.factory.TileEntityFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(QuestweftMekanism.ID)
@PrefixGameTestTemplate(false)
public final class MekanismGameTest {
    private static BlockEntity chain;
    private static final java.util.List<String> reactions = new java.util.ArrayList<>();
    private static BlockEntity standalone;
    private static int standaloneCalls;
    private static int standaloneMatches;
    private static BlockEntity observed;
    private static final Set<Object> operations = new HashSet<>();
    private static int calls;

    public static void observe(BlockEntity source, String id, Object operation, ResourceLocation recipe,
                               ItemStack input, ItemStack output) {
        if ((source == combiner || source == combinationFactory) && input.is(Items.WHEAT)
                && output.is(Items.PACKED_MUD) && ResourceLocation.parse("mekanism:combining/packed_mud").equals(recipe)) {
            if (source == combiner && id.equals(FactoryOperation.MACHINE_TASK)) combinations++;
            if (source == combinationFactory && id.equals(FactoryOperation.TASK)) factoryCombinations++;
        }
        if ((source == sawmill || source == sawOperationFactory) && input.is(Items.OAK_LOG)
                && output.is(Items.OAK_PLANKS) && ResourceLocation.parse("mekanism:sawing/log/oak").equals(recipe)) {
            if (source == sawmill && id.equals(FactoryOperation.MACHINE_TASK)) sawOperations++;
            if (source == sawOperationFactory && id.equals(FactoryOperation.TASK)) factorySawOperations++;
        }
        if ((source == infuser || source == infusionFactory) && input.is(Items.COPPER_INGOT)
                && key(output).equals("mekanism:alloy_infused")
                && ResourceLocation.parse("mekanism:metallurgic_infusing/alloy/infused").equals(recipe)) {
            if (source == infuser && id.equals(FactoryOperation.MACHINE_TASK)) infusions++;
            if (source == infusionFactory && id.equals(FactoryOperation.TASK)) factoryInfusions++;
        }
        if (source == chain && id.equals(FactoryOperation.MACHINE_TASK) && recipe != null) {
            reactions.add(key(input) + ">" + key(output));
        }
        if (source == standalone) {
            standaloneCalls++;
            if (id.equals(FactoryOperation.MACHINE_TASK) && recipe != null
                    && input.is(Items.RAW_IRON) && output.is(Items.IRON_INGOT)) standaloneMatches++;
        }
        if (source != observed) return;
        calls++;
        if (id.equals(FactoryOperation.TASK) && recipe != null && input.is(Items.RAW_IRON)
                && output.is(Items.IRON_INGOT)) operations.add(operation);
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void spsTransactions(GameTestHelper test) {
        BlockPos position = new BlockPos(1, 1, 1);
        test.setBlock(position, MekanismBlocks.SPS_CASING.defaultState());
        mekanism.common.tile.multiblock.TileEntitySPSCasing casing = test.getBlockEntity(position);
        var data = new mekanism.common.content.sps.SPSMultiblockData(casing);
        spsSource = casing;
        spsProduced = spsUsed = 0;
        data.setFormedForce(true);
        var rates = ((SpsWindow.Source)data).questweft$window();
        int amount = mekanism.common.config.MekanismConfig.general.spsInputPerAntimatter.get();
        data.inputTank.setStack(MekanismChemicals.POLONIUM.asStack(amount));
        for (int i = 1; i <= 20; i++) test.runAfterDelay(i, () -> data.tick(test.getLevel()));
        test.runAfterDelay(21, () -> {
            data.tick(test.getLevel());
            long now = test.getLevel().getGameTime();
            test.assertTrue(rates.read(now, true) == 0, "Input stock counted as a reaction");
            try {
                var process = data.getClass().getDeclaredMethod("process", long.class);
                process.setAccessible(true);
                process.invoke(data, amount + 1L);
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException(error);
            }
            test.assertTrue(data.outputTank.getStored() == 1, "Reaction failed");
            data.outputTank.setEmpty();
            ChemicalEvents.publishAmounts(casing, rates, now);
            ChemicalEvents.publishAmounts(casing, rates, now + 1);
            test.assertTrue(spsProduced == 1 && spsUsed == amount, "Stale or missing cumulative SPS event");
            test.assertTrue(rates.read(now, true) == 0, "Open tick changed a completed interval");
        });
        test.runAfterDelay(22, () -> {
            long now = test.getLevel().getGameTime();
            test.assertTrue(rates.read(now, true) == 1, "Pre-tick sample missed the completed reaction");
            data.tick(test.getLevel());
            test.assertTrue(rates.read(now, false) == amount, "Polonium overcounted requested input");
            test.assertTrue(rates.read(now, true) == 1, "Ejecting antimatter lost the reaction");
            spsSource = null;
            data.setFormedForce(false);
            test.succeed();
        });
    }

    private static String key(ItemStack stack) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    @GameTest(template = "empty", timeoutTicks = 950)
    public static void ironChain(GameTestHelper test) {
        reactions.clear();
        ironYield = 0;
        var iron = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse("mekanism:clump_iron"));
        processStage(test, 0, new ItemStack(iron));
    }

    private static void processStage(GameTestHelper test, int stage, ItemStack ingredient) {
        String[] products = {"mekanism:dirty_dust_iron", "mekanism:dust_iron", "minecraft:iron_ingot"};
        BlockPos pos = new BlockPos(stage, 1, 1);
        test.setBlock(pos, switch (stage) {
            case 0 -> MekanismBlocks.CRUSHER.defaultState();
            case 1 -> MekanismBlocks.ENRICHMENT_CHAMBER.defaultState();
            default -> MekanismBlocks.ENERGIZED_SMELTER.defaultState();
        });
        mekanism.common.tile.prefab.TileEntityElectricMachine machine = test.getBlockEntity(pos);
        chain = machine;
        var slots = machine.getInventorySlots(null);
        var input = slots.stream().filter(mekanism.common.inventory.slot.InputInventorySlot.class::isInstance)
                .findFirst().orElseThrow();
        var output = slots.stream().filter(mekanism.common.inventory.slot.OutputInventorySlot.class::isInstance)
                .findFirst().orElseThrow();
        String expected = key(ingredient) + ">" + products[stage];
        input.setStack(ingredient);
        var energy = machine.getEnergyContainer();
        energy.setEnergy(energy.getMaxEnergy());
        test.runAfterDelay(25L + machine.getTicksRequired(), () -> {
            test.assertTrue(input.isEmpty() && output.getCount() == 1 && key(output.getStack()).equals(products[stage]),
                    "Wrong output at stage " + stage);
            var next = output.getStack().copy();
            output.setEmpty();
            test.assertTrue(reactions.size() == stage + 1 && reactions.get(stage).equals(expected),
                    "Wrong operation attribution " + reactions);
            if (stage == 2) {
                test.assertTrue(ironYield == 3, "Universal output bridge mismatch");
                chain = null;
                test.succeed();
            } else processStage(test, stage + 1, next);
        });
    }

    private static BlockEntity oxidizer, crystal, spsSource;
    private static long spsProduced, spsUsed;
    private static long produced, consumed, itemYield, ironYield;

    public static void quantity(BlockEntity source, ResourceLocation id, ItemStack input, ItemStack output,
                                String chemical, long amount) {
        if (source == spsSource && id.toString().equals("questweft_mekanism:sps_antimatter_produced")
                && "mekanism:antimatter".equals(chemical)) spsProduced += amount;
        if (source == spsSource && id.toString().equals("questweft_mekanism:sps_polonium_consumed")
                && "mekanism:polonium".equals(chemical)) spsUsed += amount;
        if (source == oxidizer && id.toString().equals("questweft_mekanism:chemical_production")
                && input.is(Items.COAL) && "mekanism:carbon".equals(chemical)) produced += amount;
        if (source == crystal && id.toString().equals("questweft_mekanism:chemical_consumption")
                && "mekanism:clean_iron".equals(chemical)) consumed += amount;
        if (id.toString().equals("questweft:item_production")) {
            if ((source == combiner || source == combinationFactory) && output.is(Items.PACKED_MUD)) bricks += amount;
            if ((source == sawmill || source == sawOperationFactory) && output.is(Items.OAK_PLANKS)) planks += amount;
            if ((source == infuser || source == infusionFactory) && key(output).equals("mekanism:alloy_infused")) alloys += amount;
            if (source == crystal && key(output).equals("mekanism:crystal_iron")) itemYield += amount;
            if (source == chain) ironYield += amount;
        }
    }

    @GameTest(template = "empty", timeoutTicks = 700)
    public static void chemicalReactions(GameTestHelper test) {
        produced = consumed = itemYield = 0;
        BlockPos left = new BlockPos(0, 1, 1);
        BlockPos right = new BlockPos(2, 1, 1);
        test.setBlock(left, MekanismBlocks.CHEMICAL_OXIDIZER.defaultState());
        test.setBlock(right, MekanismBlocks.CHEMICAL_CRYSTALLIZER.defaultState());
        mekanism.common.tile.machine.TileEntityChemicalOxidizer ox = test.getBlockEntity(left);
        mekanism.common.tile.machine.TileEntityChemicalCrystallizer cr = test.getBlockEntity(right);
        oxidizer = ox;
        crystal = cr;
        ox.getInventorySlots(null).stream().filter(mekanism.common.inventory.slot.InputInventorySlot.class::isInstance)
                .findFirst().orElseThrow().setStack(new ItemStack(Items.COAL));
        var clean = mekanism.api.MekanismAPI.CHEMICAL_REGISTRY.getHolder(ResourceLocation.parse("mekanism:clean_iron")).orElseThrow();
        cr.inputTank.setStack(new mekanism.api.chemical.ChemicalStack(clean, 200));
        var output = cr.getInventorySlots(null).stream().filter(mekanism.common.inventory.slot.OutputInventorySlot.class::isInstance)
                .findFirst().orElseThrow();
        test.runAfterDelay(10, () -> {
            test.assertTrue(produced == 0 && consumed == 0 && itemYield == 0, "Unpowered stock counted");
            ox.getEnergyContainer().setEnergy(ox.getEnergyContainer().getMaxEnergy());
            cr.getEnergyContainer().setEnergy(cr.getEnergyContainer().getMaxEnergy());
        });
        long delay = 35L + Math.max(ox.getTicksRequired(), cr.getTicksRequired());
        test.runAfterDelay(delay, () -> {
            test.assertTrue(ox.gasTank.getStored() == 10 && cr.inputTank.isEmpty() && output.getCount() == 1,
                    "Chemical machines did not complete");
            ox.gasTank.setEmpty();
            output.setEmpty();
        });
        test.runAfterDelay(delay + 10, () -> {
            test.assertTrue(produced == 10 && consumed == 200 && itemYield == 1,
                    "Chemical or item credit mismatch " + produced + "/" + consumed + "/" + itemYield);
            oxidizer = crystal = null;
            test.succeed();
        });
    }

    private static Object identity(String metric, BlockEntity target) {
        return Metrics.identity(ResourceLocation.fromNamespaceAndPath(QuestweftMekanism.ID, metric), target);
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void entangloporterScope(GameTestHelper test) {
        BlockPos a = new BlockPos(0, 1, 1);
        BlockPos b = new BlockPos(2, 1, 1);
        test.setBlock(a, MekanismBlocks.QUANTUM_ENTANGLOPORTER.defaultState());
        test.setBlock(b, MekanismBlocks.QUANTUM_ENTANGLOPORTER.defaultState());
        TileEntityQuantumEntangloporter first = test.getBlockEntity(a);
        TileEntityQuantumEntangloporter second = test.getBlockEntity(b);
        test.assertTrue(identity("energy_stored", first) == null, "Unlinked Entangloporter endpoint is available");
        UUID owner = UUID.fromString("00000000-0000-4000-8000-000000000001");
        UUID other = UUID.fromString("00000000-0000-4000-8000-000000000002");
        var shared = new FrequencyIdentity("SharedBuffers", SecurityMode.PRIVATE, owner);
        var distinct = new FrequencyIdentity("SharedBuffers", SecurityMode.PRIVATE, other);
        try {
            first.setFrequency(FrequencyType.INVENTORY, shared, owner);
            second.setFrequency(FrequencyType.INVENTORY, shared, owner);
            for (String metric : new String[]{"energy_stored", "chemical_stock"}) {
                Object key = identity(metric, first);
                test.assertTrue(key != null && key == identity(metric, second), "Shared Entangloporter frequency counted twice");
            }
            test.assertTrue(identity("machine_active", first) != identity("machine_active", second), "Local tasks merged");
            second.setFrequency(FrequencyType.INVENTORY, distinct, other);
            test.assertTrue(identity("energy_stored", second) != null && identity("energy_stored", first) != identity("energy_stored", second),
                    "Independent private frequencies with the same name merged");
            first.removeFrequency(FrequencyType.INVENTORY, shared, owner);
            test.assertTrue(identity("energy_stored", first) == null, "Removed Entangloporter frequency still available");
        } finally {
            first.removeFrequency(FrequencyType.INVENTORY, shared, owner);
            second.removeFrequency(FrequencyType.INVENTORY, distinct, other);
        }
        test.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void qioFrequencyScope(GameTestHelper test) {
        BlockPos a = new BlockPos(0, 1, 1);
        BlockPos b = new BlockPos(2, 1, 1);
        test.setBlock(a, MekanismBlocks.QIO_DRIVE_ARRAY.defaultState());
        test.setBlock(b, MekanismBlocks.QIO_DRIVE_ARRAY.defaultState());
        TileEntityQIODriveArray first = test.getBlockEntity(a);
        TileEntityQIODriveArray second = test.getBlockEntity(b);
        test.assertTrue(identity("qio_stock", first) == null, "Unlinked QIO endpoint is available");
        UUID owner = UUID.fromString("00000000-0000-4000-8000-000000000001");
        UUID other = UUID.fromString("00000000-0000-4000-8000-000000000002");
        var shared = new FrequencyIdentity("QuestweftTest", SecurityMode.PRIVATE, owner);
        var distinct = new FrequencyIdentity("QuestweftTest", SecurityMode.PRIVATE, other);
        try {
            first.setFrequency(FrequencyType.QIO, shared, owner);
            second.setFrequency(FrequencyType.QIO, shared, owner);
            for (String metric : new String[]{"qio_stock", "qio_capacity", "qio_types", "qio_drives", "qio_type_capacity"}) {
                Object key = identity(metric, first);
                test.assertTrue(key != null && key == identity(metric, second), "Shared QIO frequency counted twice");
            }
            test.assertTrue(identity("machine_active", first) != identity("machine_active", second), "Local tasks merged");
            second.setFrequency(FrequencyType.QIO, distinct, other);
            test.assertTrue(identity("qio_stock", second) != null && identity("qio_stock", first) != identity("qio_stock", second),
                    "Independent private frequencies with the same name merged");
            first.removeFrequency(FrequencyType.QIO, shared, owner);
            test.assertTrue(identity("qio_stock", first) == null, "Removed QIO frequency still available");
        } finally {
            first.removeFrequency(FrequencyType.QIO, shared, owner);
            second.removeFrequency(FrequencyType.QIO, distinct, other);
        }
        test.succeed();
    }

    @GameTest(template = "matrix", timeoutTicks = 140)
    public static void inductionMatrixScope(GameTestHelper test) {
        BlockPos a = new BlockPos(0, 1, 1);
        BlockPos b = new BlockPos(3, 1, 1);
        BlockPos provider = new BlockPos(2, 1, 1);
        BlockPos cell = new BlockPos(1, 1, 1);
        BlockPos frame = new BlockPos(1, 2, 1);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(3, 2, 2))) {
            var block = pos.equals(cell) ? MekanismBlocks.BASIC_INDUCTION_CELL.defaultState()
                    : pos.equals(provider) ? MekanismBlocks.BASIC_INDUCTION_PROVIDER.defaultState()
                    : pos.equals(a) || pos.equals(b) ? MekanismBlocks.INDUCTION_PORT.defaultState()
                    : MekanismBlocks.INDUCTION_CASING.defaultState();
            test.setBlock(pos.immutable(), block);
        }
        TileEntityInductionCasing first = test.getBlockEntity(a);
        TileEntityInductionCasing second = test.getBlockEntity(b);
        test.runAfterDelay(40, () -> {
            var matrix = first.getMultiblock();
            test.assertTrue(matrix.isFormed() && matrix.getStorageCap() > 0, "Matrix did not form");
            test.assertTrue(matrix.getCellCount() == 1 && matrix.getProviderCount() == 1, "Incorrect installed hardware");
            test.assertTrue(matrix.getTransferCap() > 0 && matrix.getEnergy() == 0, "Incorrect provider limit or initial charge");
            for (String metric : new String[]{"matrix_cells", "matrix_providers", "matrix_transfer", "matrix_energy",
                    "matrix_capacity", "matrix_formed", "matrix_input", "matrix_output",
                    "matrix_capacity_fe", "energy_stored"}) {
                test.assertTrue(identity(metric, first) == matrix && identity(metric, second) == matrix,
                        "Duplicate matrix measurement for " + metric);
            }
            test.assertTrue(identity("energy_stored", test.getBlockEntity(cell)) == matrix, "Cell counted twice");
            test.assertTrue(QuestweftMekanism.energyStored(first, "mekanism:induction_casing") == -1,
                    "Energy filter ignored the bound port");
            test.setBlock(frame, Blocks.AIR);
        });
        test.runAfterDelay(80, () -> {
            for (String metric : new String[]{"matrix_capacity", "matrix_cells", "matrix_providers", "matrix_transfer", "matrix_energy"}) {
                test.assertTrue(identity(metric, first) == null, "Dismantled matrix still counted for " + metric);
            }
            test.assertTrue(QuestweftMekanism.energyStored(second, "") == -1, "Stale matrix energy");
            test.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void chemicalStorage(GameTestHelper test) {
        BlockPos pos = new BlockPos(1, 1, 1);
        test.setBlock(pos, MekanismBlocks.BASIC_CHEMICAL_TANK.defaultState());
        TileEntityChemicalTank tank = test.getBlockEntity(pos);
        test.assertTrue(identity("chemical_stock", tank) == tank, "Standalone tank should remain local");
        test.assertTrue(QuestweftMekanism.chemicalStock(tank, "mekanism:hydrogen") == 0, "Empty tank unavailable");
        tank.getChemicalTank().setStack(MekanismChemicals.HYDROGEN.asStack(1234));
        test.assertTrue(QuestweftMekanism.chemicalStock(tank, "mekanism:hydrogen") == 1234, "Wrong hydrogen amount");
        test.assertTrue(QuestweftMekanism.chemicalStock(tank, "mekanism:oxygen") == 0, "Chemical filter ignored");
        test.assertTrue(QuestweftMekanism.chemicalStock(tank, "questweft:missing") == -1, "Unknown ID treated as zero");
        tank.getChemicalTank().setStack(MekanismChemicals.OXYGEN.asStack(10));
        test.assertTrue(QuestweftMekanism.chemicalStock(tank, "mekanism:hydrogen") == 0, "Stale tank reading");
        test.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void standaloneSmelting(GameTestHelper test) {
        test.assertTrue(TaskTypes.TYPES.containsKey(ResourceLocation.parse(FactoryOperation.MACHINE_TASK)),
                "Missing standalone machine task");
        BlockPos pos = new BlockPos(1, 1, 1);
        test.setBlock(pos, MekanismBlocks.ENERGIZED_SMELTER.defaultState());
        mekanism.common.tile.machine.TileEntityEnergizedSmelter smelter = test.getBlockEntity(pos);
        standalone = smelter;
        standaloneCalls = standaloneMatches = 0;
        var energy = smelter.getEnergyContainer();
        var slots = smelter.getInventorySlots(null);
        var output = slots.stream().filter(mekanism.common.inventory.slot.OutputInventorySlot.class::isInstance)
                .findFirst().orElseThrow();
        var input = slots.stream().filter(mekanism.common.inventory.slot.InputInventorySlot.class::isInstance)
                .findFirst().orElseThrow();
        input.setStack(new ItemStack(Items.RAW_IRON, 1));
        test.runAfterDelay(10, () -> {
            test.assertTrue(standaloneCalls == 0 && input.getCount() == 1, "Unpowered machine earned progress");
            energy.setEnergy(energy.getMaxEnergy());
        });
        test.runAfterDelay(25L + smelter.getTicksRequired(), () -> {
            test.assertTrue(input.isEmpty() && output.getCount() == 1 && output.getStack().is(Items.IRON_INGOT),
                    "Standalone smelter failed to produce the expected ingot");
            test.assertTrue(standaloneCalls == 1 && standaloneMatches == 1, "Incorrect standalone credit");
            output.setEmpty();
        });
        test.runAfterDelay(35L + smelter.getTicksRequired(), () -> {
            test.assertTrue(standaloneCalls == 1, "Output extraction counted as processing");
            standalone = null;
            test.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void parallelSmelting(GameTestHelper test) {
        var id = ResourceLocation.parse("questweft_mekanism:factory_lanes");
        test.assertTrue(TaskTypes.TYPES.containsKey(id), "Missing FTB factory task");
        var fusion = ResourceLocation.parse("questweft_mekanism:fusion_burning");
        test.assertTrue(TaskTypes.TYPES.containsKey(fusion) == ModList.get().isLoaded("mekanismgenerators"),
                "Generators task registration does not match the loaded mods");

        BlockPos pos = new BlockPos(1, 1, 1);
        test.setBlock(pos, MekanismBlocks.getFactory(FactoryTier.BASIC, FactoryType.SMELTING).defaultState());
        TileEntityFactory<?> factory = test.getBlockEntity(pos);
        observed = factory;
        operations.clear();
        calls = 0;
        var energy = factory.getEnergyContainer();
        energy.setEnergy(energy.getMaxEnergy());
        test.assertTrue(QuestweftMekanism.energyStored(factory, "") == energy.getEnergy(), "Wrong initial joules");
        if (factory.isSorting()) factory.toggleSorting();
        factory.getInventorySlots(null).stream().filter(FactoryInputInventorySlot.class::isInstance).limit(2)
                .forEach(slot -> slot.setStack(new ItemStack(Items.RAW_IRON, 1)));

        test.runAfterDelay(10, () -> {
            test.assertTrue(QuestweftMekanism.factoryLanes(factory, "") == 2, "Expected two processing lanes");
            test.assertTrue(QuestweftMekanism.factoryLanes(factory, "minecraft:furnace") == -1, "Block filter ignored");
            test.assertTrue(factory.getLastUsage() > 0, "Running factory consumed no energy");
            energy.setEnergy(0);
        });
        test.runAfterDelay(15, () -> {
            test.assertTrue(QuestweftMekanism.factoryLanes(factory, "") == 0, "Stalled lanes counted");
            test.assertTrue(factory.getLastUsage() == 0, "Power loss did not stop consumption");
            test.assertTrue(calls == 0, "Stalled lanes reported operations");
            energy.setEnergy(energy.getMaxEnergy());
        });
        test.runAfterDelay(15L + factory.getTicksRequired() + 10, () -> {
            int ingots = factory.getInventorySlots(null).stream().filter(slot -> slot.getStack().is(Items.IRON_INGOT))
                    .mapToInt(slot -> slot.getCount()).sum();
            test.assertTrue(ingots == 2, "Expected one ingot per lane");
            test.assertTrue(calls == 2 && operations.size() == 2, "Expected two distinct committed operations");
            observed = null;
            test.succeed();
        });
    }
    private static BlockEntity combiner, combinationFactory;
    private static int combinations, factoryCombinations, bricks;

    @GameTest(template = "empty", timeoutTicks = 550)
    public static void combineItems(GameTestHelper test) {
        var left = new BlockPos(0, 1, 1);
        var right = new BlockPos(2, 1, 1);
        test.setBlock(left, MekanismBlocks.COMBINER.defaultState());
        test.setBlock(right, MekanismBlocks.getFactory(FactoryTier.BASIC, FactoryType.COMBINING).defaultState());
        mekanism.common.tile.machine.TileEntityCombiner machine = test.getBlockEntity(left);
        mekanism.common.tile.factory.TileEntityCombiningFactory factory = test.getBlockEntity(right);
        combiner = machine;
        combinationFactory = factory;
        combinations = factoryCombinations = bricks = 0;
        if (factory.isSorting()) factory.toggleSorting();
        machine.getInventorySlots(null).stream().filter(mekanism.common.inventory.slot.InputInventorySlot.class::isInstance)
                .findFirst().orElseThrow().setStack(new ItemStack(Items.WHEAT));
        factory.getInventorySlots(null).stream().filter(FactoryInputInventorySlot.class::isInstance).limit(2)
                .forEach(slot -> slot.setStack(new ItemStack(Items.WHEAT)));
        var extraInput = machine.getInventorySlots(null).stream()
                .filter(mekanism.common.inventory.slot.InputInventorySlot.class::isInstance).skip(1).findFirst().orElseThrow();
        var extraFactory = factory.getInventorySlots(null).stream()
                .filter(slot -> !(slot instanceof FactoryInputInventorySlot))
                .filter(mekanism.common.inventory.slot.InputInventorySlot.class::isInstance).findFirst().orElseThrow();
        extraInput.setStack(new ItemStack(Items.MUD));
        extraFactory.setStack(new ItemStack(Items.MUD, 2));
        test.runAfterDelay(10, () -> {
            test.assertTrue(combinations == 0 && factoryCombinations == 0 && bricks == 0, "Stalled combination counted");
            machine.getEnergyContainer().setEnergy(machine.getEnergyContainer().getMaxEnergy());
            factory.getEnergyContainer().setEnergy(factory.getEnergyContainer().getMaxEnergy());
        });
        test.runAfterDelay(40L + Math.max(machine.getTicksRequired(), factory.getTicksRequired()), () -> {
            test.assertTrue(extraInput.isEmpty() && extraFactory.isEmpty(), "Combination stalled");
            test.assertTrue(combinations == 1 && factoryCombinations == 2 && bricks == 3,
                    "Incorrect combination counts " + combinations + "/" + factoryCombinations + "/" + bricks);
            combiner = combinationFactory = null;
            test.succeed();
        });
    }

    private static BlockEntity sawmill, sawOperationFactory;
    private static int sawOperations, factorySawOperations, planks;

    @GameTest(template = "empty", timeoutTicks = 550)
    public static void sawLogs(GameTestHelper test) {
        var left = new BlockPos(0, 1, 1);
        var right = new BlockPos(2, 1, 1);
        test.setBlock(left, MekanismBlocks.PRECISION_SAWMILL.defaultState());
        test.setBlock(right, MekanismBlocks.getFactory(FactoryTier.BASIC, FactoryType.SAWING).defaultState());
        mekanism.common.tile.machine.TileEntityPrecisionSawmill machine = test.getBlockEntity(left);
        mekanism.common.tile.factory.TileEntitySawingFactory factory = test.getBlockEntity(right);
        sawmill = machine;
        sawOperationFactory = factory;
        sawOperations = factorySawOperations = planks = 0;
        if (factory.isSorting()) factory.toggleSorting();
        machine.getInventorySlots(null).stream().filter(mekanism.common.inventory.slot.InputInventorySlot.class::isInstance)
                .findFirst().orElseThrow().setStack(new ItemStack(Items.OAK_LOG));
        factory.getInventorySlots(null).stream().filter(FactoryInputInventorySlot.class::isInstance).limit(2)
                .forEach(slot -> slot.setStack(new ItemStack(Items.OAK_LOG)));
        test.runAfterDelay(10, () -> {
            test.assertTrue(sawOperations == 0 && factorySawOperations == 0 && planks == 0, "Stalled sawing counted");
            machine.getEnergyContainer().setEnergy(machine.getEnergyContainer().getMaxEnergy());
            factory.getEnergyContainer().setEnergy(factory.getEnergyContainer().getMaxEnergy());
        });
        test.runAfterDelay(40L + Math.max(machine.getTicksRequired(), factory.getTicksRequired()), () -> {
            test.assertTrue(sawOperations == 1 && factorySawOperations == 2 && planks == 18,
                    "Incorrect sawing counts " + sawOperations + "/" + factorySawOperations + "/" + planks);
            sawmill = sawOperationFactory = null;
            test.succeed();
        });
    }

    private static BlockEntity infuser, infusionFactory;
    private static int infusions, factoryInfusions, alloys;

    @GameTest(template = "empty", timeoutTicks = 550)
    public static void chemicalInfusion(GameTestHelper test) {
        var left = new BlockPos(0, 1, 1);
        var right = new BlockPos(2, 1, 1);
        test.setBlock(left, MekanismBlocks.METALLURGIC_INFUSER.defaultState());
        test.setBlock(right, MekanismBlocks.getFactory(FactoryTier.BASIC, FactoryType.INFUSING).defaultState());
        mekanism.common.tile.machine.TileEntityMetallurgicInfuser machine = test.getBlockEntity(left);
        mekanism.common.tile.factory.TileEntityItemStackChemicalToItemStackFactory factory = test.getBlockEntity(right);
        infuser = machine;
        infusionFactory = factory;
        infusions = factoryInfusions = alloys = 0;
        var redstone = mekanism.api.MekanismAPI.CHEMICAL_REGISTRY.getHolder(ResourceLocation.parse("mekanism:redstone")).orElseThrow();
        machine.infusionTank.setStack(new mekanism.api.chemical.ChemicalStack(redstone, 10));
        factory.getChemicalTank().setStack(new mekanism.api.chemical.ChemicalStack(redstone, 20));
        if (factory.isSorting()) factory.toggleSorting();
        machine.getInventorySlots(null).stream().filter(mekanism.common.inventory.slot.InputInventorySlot.class::isInstance)
                .findFirst().orElseThrow().setStack(new ItemStack(Items.COPPER_INGOT));
        factory.getInventorySlots(null).stream().filter(FactoryInputInventorySlot.class::isInstance).limit(2)
                .forEach(slot -> slot.setStack(new ItemStack(Items.COPPER_INGOT)));
        test.runAfterDelay(10, () -> {
            test.assertTrue(infusions == 0 && factoryInfusions == 0 && alloys == 0, "Stalled infusion counted");
            machine.getEnergyContainer().setEnergy(machine.getEnergyContainer().getMaxEnergy());
            factory.getEnergyContainer().setEnergy(factory.getEnergyContainer().getMaxEnergy());
        });
        test.runAfterDelay(40L + Math.max(machine.getTicksRequired(), factory.getTicksRequired()), () -> {
            test.assertTrue(machine.infusionTank.isEmpty() && factory.getChemicalTank().isEmpty(), "Infusion stalled");
            test.assertTrue(infusions == 1 && factoryInfusions == 2 && alloys == 3,
                    "Incorrect infusion counts " + infusions + "/" + factoryInfusions + "/" + alloys);
            infuser = infusionFactory = null;
            test.succeed();
        });
    }

    @GameTest(template = "matrix", timeoutTicks = 120)
    public static void networkTopology(GameTestHelper test) {
        var left = new BlockPos(0, 1, 1);
        var middle = left.east();
        var right = middle.east();
        for (var pos : new BlockPos[]{left, middle, right}) {
            test.setBlock(pos, MekanismBlocks.BASIC_UNIVERSAL_CABLE.defaultState());
            test.setBlock(pos.above(), MekanismBlocks.BASIC_PRESSURIZED_TUBE.defaultState());
            test.setBlock(pos.below(), MekanismBlocks.BASIC_LOGISTICAL_TRANSPORTER.defaultState());
        }
        test.runAfterDelay(15, () -> {
            var a = identity("cable_nodes", test.getBlockEntity(left));
            test.assertTrue(a instanceof mekanism.common.content.network.EnergyNetwork energy
                    && energy.transmittersSize() == 3 && energy.getCapacity() > 0
                    && a == identity("cable_capacity", test.getBlockEntity(right)), "Cable network mismatch");
            test.assertTrue(identity("pipe_transfer", test.getBlockEntity(left)) == null, "Cable counted as a pipe");
            var tube = identity("tube_transfer", test.getBlockEntity(left.above()));
            test.assertTrue(tube instanceof mekanism.common.content.network.ChemicalNetwork chemical
                    && chemical.transmittersSize() == 3 && tube == identity("tube_capacity", test.getBlockEntity(right.above())),
                    "Tube network mismatch");
            var transport = identity("transporter_nodes", test.getBlockEntity(left.below()));
            test.assertTrue(transport instanceof mekanism.common.content.network.InventoryNetwork inventory
                    && inventory.transmittersSize() == 3 && transport == identity("transporter_nodes", test.getBlockEntity(right.below())),
                    "Transport network mismatch");
            test.setBlock(middle, Blocks.AIR);
        });
        test.runAfterDelay(35, () -> {
            var a = identity("cable_nodes", test.getBlockEntity(left));
            var b = identity("cable_nodes", test.getBlockEntity(right));
            test.assertTrue(a != null && b != null && a != b, "Cable split retained shared identity");
            test.setBlock(middle, MekanismBlocks.BASIC_UNIVERSAL_CABLE.defaultState());
        });
        test.runAfterDelay(55, () -> {
            var a = identity("cable_nodes", test.getBlockEntity(left));
            test.assertTrue(a != null && a == identity("cable_nodes", test.getBlockEntity(right)), "Cable merge left stale identity");
            test.succeed();
        });
    }

    @GameTest(template = "matrix", timeoutTicks = 80)
    public static void pipeThroughput(GameTestHelper test) {
        var inlet = new BlockPos(0, 1, 1);
        var outlet = inlet.east();
        var sink = outlet.east();
        test.setBlock(inlet, MekanismBlocks.BASIC_MECHANICAL_PIPE.defaultState());
        test.setBlock(outlet, MekanismBlocks.BASIC_MECHANICAL_PIPE.defaultState());
        test.setBlock(sink, MekanismBlocks.BASIC_FLUID_TANK.defaultState());
        test.runAfterDelay(15, () -> {
            var network = (mekanism.common.content.network.FluidNetwork) identity("pipe_transfer", test.getBlockEntity(inlet));
            test.assertTrue(network != null && network == identity("pipe_nodes", test.getBlockEntity(outlet))
                    && network.transmittersSize() == 2 && network.getPrevTransferAmount() == 0, "Unexpected idle pipe state");
            var water = new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 250);
            network.fluidTank.setStack(water);
            test.assertTrue(network.getPrevTransferAmount() == 0, "Stock changed transfer reading");
            test.runAfterDelay(1, () -> {
                mekanism.common.tile.TileEntityFluidTank tank = test.getBlockEntity(sink);
                test.assertTrue(network.getPrevTransferAmount() == 250 && tank.fluidTank.getFluidAmount() == 250, "Pipe delivery mismatch");
                test.runAfterDelay(2, () -> {
                    test.assertTrue(network.getPrevTransferAmount() == 0, "Stale pipe output");
                    test.succeed();
                });
            });
        });
    }
}
