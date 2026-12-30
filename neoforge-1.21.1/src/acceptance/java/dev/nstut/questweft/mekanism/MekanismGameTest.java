package dev.nstut.questweft.mekanism;

import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.ChapterGroup;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.task.Task;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import dev.nstut.questweft.api.Metrics;
import mekanism.api.security.SecurityMode;
import mekanism.api.Action;
import mekanism.api.AutomationType;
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
    private static BlockEntity importer, exporter, lastPipe;
    private static long imported, exported, delivered;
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

    @GameTest(template = "reactor", timeoutTicks = 240)
    public static void spsTransactions(GameTestHelper test) {
        BlockPos feed = new BlockPos(0, 3, 3);
        var shell = new java.util.ArrayList<mekanism.common.tile.multiblock.TileEntitySPSCasing>();
        for (BlockPos cursor : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(6, 6, 6))) {
            int x = Math.abs(cursor.getX() - 3), y = Math.abs(cursor.getY() - 3), z = Math.abs(cursor.getZ() - 3);
            if (Math.max(x, Math.max(y, z)) != 3 || x + y + z > 7) continue;
            var pos = cursor.immutable();
            test.setBlock(pos, pos.equals(feed) ? MekanismBlocks.SPS_PORT.defaultState() : MekanismBlocks.SPS_CASING.defaultState());
            shell.add(test.getBlockEntity(pos));
        }
        test.setBlock(feed.east(), MekanismBlocks.SUPERCHARGED_COIL.defaultState());
        mekanism.common.tile.multiblock.TileEntitySPSPort port = test.getBlockEntity(feed);
        var energy = port.getEnergyContainers(null).getFirst();
        int amount = mekanism.common.config.MekanismConfig.general.spsInputPerAntimatter.get();
        test.runAfterDelay(50, () -> {
            var data = port.getMultiblock();
            test.assertTrue(data.isFormed(), "Block-built SPS failed formation");
            var masters = shell.stream().filter(c -> c.isMaster()).toList();
            test.assertTrue(masters.size() == 1, "SPS must elect one source");
            spsSource = masters.getFirst();
            spsProduced = spsUsed = 0;
            test.assertTrue(identity("sps_antimatter", port) == data && identity("sps_formed", spsSource) == data,
                    "SPS endpoints disagree");
            data.inputTank.setStack(MekanismChemicals.POLONIUM.asStack(amount));
        });
        test.runAfterDelay(75, () -> {
            var data = port.getMultiblock();
            var rates = ((SpsWindow.Source)data).questweft$window();
            test.assertTrue(rates.read(test.getLevel().getGameTime(), true) == 0 && spsUsed == 0,
                    "Unpowered stock counted as production");
            energy.setEnergy(energy.getMaxEnergy());
        });
        test.runAfterDelay(80, () -> {
            var data = port.getMultiblock();
            var rates = ((SpsWindow.Source)data).questweft$window();
            test.assertTrue(data.outputTank.getStored() == 1 && data.inputTank.isEmpty(), "Coil failed conversion");
            data.outputTank.setEmpty();
            test.assertTrue(spsProduced == 1 && spsUsed == amount, "Master published wrong reaction quantities");
            long now = test.getLevel().getGameTime();
            test.assertTrue(rates.read(now, false) == amount && rates.read(now, true) == 1, "SPS output removal erased history");
        });
        test.runAfterDelay(110, () -> {
            var rates = ((SpsWindow.Source)port.getMultiblock()).questweft$window();
            test.assertTrue(rates.read(test.getLevel().getGameTime(), true) == 0 && spsProduced == 1 && spsUsed == amount,
                    "Idle SPS replayed a transaction");
            test.setBlock(new BlockPos(6, 6, 3), Blocks.AIR);
        });
        test.runAfterDelay(150, () -> {
            test.assertTrue(!port.getMultiblock().isFormed() && identity("sps_antimatter", port) == null,
                    "Broken SPS still counted");
            spsSource = null;
            System.out.println("Questweft block-built SPS reaction and removal passed");
            test.succeed();
        });
    }

    @GameTest(template = "plant", timeoutTicks = 200)
    public static void boilerSteam(GameTestHelper test) {
        for (BlockPos cursor : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(4, 4, 4))) {
            BlockPos p = cursor.immutable();
            if (p.getX() % 4 == 0 || p.getZ() % 4 == 0 || p.getY() % 4 == 0) {
                test.setBlock(p, MekanismBlocks.BOILER_CASING.defaultState());
            } else if (p.getY() == 2) test.setBlock(p, MekanismBlocks.PRESSURE_DISPERSER.defaultState());
        }
        test.setBlock(new BlockPos(2, 1, 2), MekanismBlocks.SUPERHEATING_ELEMENT.defaultState());
        mekanism.common.tile.multiblock.TileEntityBoilerCasing casing = test.getBlockEntity(BlockPos.ZERO);
        test.runAfterDelay(50, () -> {
            var data = casing.getMultiblock();
            test.assertTrue(data.isFormed() && data.superheatingElements == 1, "Boiler formation failed");
            test.assertTrue(identity("boiler_steam", casing) == data, "Missing boiler identity");
            data.waterTank.setStack(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000));
        });
        test.runAfterDelay(60, () -> {
            var data = casing.getMultiblock();
            test.assertTrue(data.steamTank.isEmpty(), "Cold boiler generated steam");
            data.heatCapacitor.setHeat(1500 * data.heatCapacitor.getHeatCapacity());
        });
        test.runAfterDelay(85, () -> {
            var data = casing.getMultiblock();
            test.assertTrue(data.steamTank.getStored() > 0 && data.waterTank.getFluidAmount() < 1000, "Boiler failed to produce steam");
            test.setBlock(new BlockPos(2, 2, 2), Blocks.AIR);
        });
        test.runAfterDelay(130, () -> {
            test.assertTrue(identity("boiler_steam", casing) == null, "Invalid boiler retained steam measurement");
            System.out.println("Questweft boiler steam and invalidation passed");
            test.succeed();
        });
    }

    @GameTest(template = "plant", timeoutTicks = 200)
    public static void evaporation(GameTestHelper test) {
        BlockPos controller = new BlockPos(1, 1, 0);
        for (BlockPos cursor : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(3, 4, 3))) {
            BlockPos p = cursor.immutable();
            if (p.getX() % 3 == 0 || p.getZ() % 3 == 0 || p.getY() == 0)
                test.setBlock(p, p.equals(controller) ? MekanismBlocks.THERMAL_EVAPORATION_CONTROLLER.defaultState()
                        : MekanismBlocks.THERMAL_EVAPORATION_BLOCK.defaultState());
        }
        mekanism.common.tile.multiblock.TileEntityThermalEvaporationController tile = test.getBlockEntity(controller);
        test.runAfterDelay(50, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(data.isFormed() && data.height() == 5, "Evaporation tower did not form");
            test.assertTrue(identity("evaporation_output", tile) == data, "Missing evaporation identity");
            data.inputTank.setStack(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 10000));
            data.heatCapacitor.setHeat(2000 * data.heatCapacitor.getHeatCapacity());
        });
        test.runAfterDelay(110, () -> {
            var data = tile.getMultiblock();
            test.assertTrue(data.outputTank.getFluidAmount() > 0 && data.inputTank.getFluidAmount() < 10000, "No evaporation");
            test.setBlock(BlockPos.ZERO, Blocks.AIR);
        });
        test.runAfterDelay(160, () -> {
            test.assertTrue(identity("evaporation_output", tile) == null, "Stale brine after dismantling");
            System.out.println("Questweft evaporation and invalidation passed");
            test.succeed();
        });
    }

    private static String key(ItemStack stack) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    @GameTest(template = "empty", timeoutTicks = 3250)
    public static void ironChain(GameTestHelper test) {
        reactions.clear();
        ironYield = 0;
        new IronTrial(test).dissolve();
    }

    // A single physical ore. Transfer the actual stacks between machines, including
    // enough slurry for one crystal. Retain the rest in the washer for inspection.
    private static final class IronTrial {
        private final GameTestHelper test;
        private final BlockPos start = new BlockPos(0, 1, 0);
        private final dev.ftb.mods.ftbquests.quest.TeamData owner, rival;
        private final Task acid, dissolved, washed, crystallized, chloride, oxygen, wrong, products, machines, factories;
        private final java.util.List<Task> tasks;
        private mekanism.common.tile.machine.TileEntityChemicalWasher washer;

        IronTrial(GameTestHelper test) {
            this.test = test;
            var file = ServerQuestFile.INSTANCE;
            var quest = new Quest(727101, new Chapter(727102, file, new ChapterGroup(727103, file)));
            owner = file.getOrCreateTeamData(UUID.randomUUID());
            rival = file.getOrCreateTeamData(UUID.randomUUID());
            acid = chemicalTask(test, quest, 727104, ChemicalEvents.GAS, "mekanism:sulfuric_acid", "minecraft:iron_ore");
            dissolved = chemicalTask(test, quest, 727105, ChemicalEvents.SLURRY, "mekanism:dirty_iron", "minecraft:iron_ore");
            washed = chemicalTask(test, quest, 727106, ChemicalEvents.WASH_OUTPUT, "mekanism:clean_iron", "");
            crystallized = transitTask(test, quest, 727107, ResourceLocation.parse("questweft_mekanism:chemical_consumption"), "mekanism:clean_iron");
            chloride = chemicalTask(test, quest, 727108, ChemicalEvents.GAS, "mekanism:hydrogen_chloride", "mekanism:crystal_iron");
            oxygen = chemicalTask(test, quest, 727109, ChemicalEvents.GAS, "mekanism:oxygen", "mekanism:shard_iron");
            wrong = chemicalTask(test, quest, 727110, ChemicalEvents.GAS, "mekanism:oxygen", "mekanism:crystal_iron");
            products = transitTask(test, quest, 727111, ResourceLocation.parse("questweft:item_production"), "");
            machines = transitTask(test, quest, 727112, ResourceLocation.parse(FactoryOperation.MACHINE_TASK), "");
            factories = transitTask(test, quest, 727113, ResourceLocation.parse(FactoryOperation.TASK), "");
            tasks = java.util.List.of(acid, dissolved, washed, crystallized, chloride, oxygen, wrong, products, machines, factories);
        }

        private void select(BlockEntity machine) {
            link(test, owner.getTeamId(), null);
            link(test, owner.getTeamId(), machine);
        }

        private static mekanism.api.chemical.ChemicalStack gas(String id, long amount) {
            var chemical = mekanism.api.MekanismAPI.CHEMICAL_REGISTRY.getHolder(ResourceLocation.parse("mekanism:" + id)).orElseThrow();
            return new mekanism.api.chemical.ChemicalStack(chemical, amount);
        }

        void dissolve() {
            test.setBlock(start, MekanismBlocks.CHEMICAL_DISSOLUTION_CHAMBER.defaultState());
            mekanism.common.tile.machine.TileEntityChemicalDissolutionChamber chamber = test.getBlockEntity(start);
            select(chamber);
            var input = chamber.getInventorySlots(null).stream().filter(mekanism.common.inventory.slot.InputInventorySlot.class::isInstance)
                    .findFirst().orElseThrow();
            chamber.injectTank.setStack(gas("sulfuric_acid", 1000));
            input.setStack(new ItemStack(Items.IRON_ORE));
            test.runAfterDelay(15, () -> {
                test.assertTrue(tasks.stream().allMatch(task -> owner.getProgress(task) == 0), "Unpowered ore credited");
                chamber.getEnergyContainer().setEnergy(chamber.getEnergyContainer().getMaxEnergy());
            });
            test.runAfterDelay(50L + chamber.getTicksRequired(), () -> {
                long spent = 1000 - chamber.injectTank.getStored();
                System.out.println("ORE_DISSOLVE ore=" + input.getCount() + " acid=" + spent + "/" + owner.getProgress(acid)
                        + " dirty=" + chamber.outputTank.getStored() + "/" + owner.getProgress(dissolved));
                test.assertTrue(input.isEmpty() && chamber.outputTank.getStored() == 1000 && owner.getProgress(dissolved) == 1000
                        && spent > 0 && owner.getProgress(acid) == spent, "Dissolution did not balance");
                var dirty = chamber.outputTank.getStack().copy();
                chamber.outputTank.setEmpty();
                wash(dirty);
            });
        }

        private void wash(mekanism.api.chemical.ChemicalStack dirty) {
            test.setBlock(start, MekanismBlocks.CHEMICAL_WASHER.defaultState());
            washer = test.getBlockEntity(start);
            select(washer);
            washer.inputTank.setStack(dirty);
            washer.fluidTank.setStack(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 5000));
            for (int tick = 5; tick < 1050; tick += 100) test.runAfterDelay(tick, () ->
                    washer.getEnergyContainer().setEnergy(washer.getEnergyContainer().getMaxEnergy()));
            test.runAfterDelay(1060, () -> {
                test.assertTrue(washer.inputTank.isEmpty() && washer.fluidTank.isEmpty()
                        && washer.outputTank.getStored() == 1000 && owner.getProgress(washed) == 1000,
                        "Washer output=" + washer.outputTank.getStored() + " credit=" + owner.getProgress(washed));
                var clean = washer.outputTank.extract(200, mekanism.api.Action.EXECUTE, mekanism.api.AutomationType.INTERNAL);
                var pos = start.east(2);
                test.setBlock(pos, MekanismBlocks.CHEMICAL_CRYSTALLIZER.defaultState());
                mekanism.common.tile.machine.TileEntityChemicalCrystallizer chamber = test.getBlockEntity(pos);
                select(chamber);
                chamber.inputTank.setStack(clean);
                chamber.getEnergyContainer().setEnergy(chamber.getEnergyContainer().getMaxEnergy());
                test.runAfterDelay(chamber.getTicksRequired() + 25L, () -> {
                    var output = take(chamber.getInventorySlots(null), "mekanism:crystal_iron");
                    test.assertTrue(chamber.inputTank.isEmpty() && owner.getProgress(crystallized) == 200
                            && owner.getProgress(products) == 1, "Expected exactly one crystal");
                    assisted(output, false);
                });
            });
        }

        private ItemStack take(java.util.List<mekanism.api.inventory.IInventorySlot> slots, String id) {
            var slot = slots.stream().filter(s -> key(s.getStack()).equals(id)).findFirst().orElseThrow();
            var output = slot.getStack().copy();
            test.assertTrue(output.getCount() == 1, "Wrong quantity " + output);
            slot.setEmpty();
            return output;
        }

        private void assisted(ItemStack ingredient, boolean factory) {
            var pos = start.east(2);
            test.setBlock(pos, factory ? MekanismBlocks.getFactory(FactoryTier.BASIC, FactoryType.PURIFYING).defaultState()
                    : MekanismBlocks.CHEMICAL_INJECTION_CHAMBER.defaultState());
            mekanism.common.tile.base.TileEntityMekanism machine = test.getBlockEntity(pos);
            select(machine);
            var line = factory ? (mekanism.common.tile.factory.TileEntityItemStackChemicalToItemStackFactory) machine : null;
            var injector = factory ? null : (mekanism.common.tile.machine.TileEntityChemicalInjectionChamber) machine;
            var energy = factory ? line.getEnergyContainer() : injector.getEnergyContainer();
            var tank = factory ? line.getChemicalTank() : injector.chemicalTank;
            if (factory && line.isSorting()) line.toggleSorting();
            var slots = machine.getInventorySlots(null);
            var input = slots.stream().filter(s -> factory ? s instanceof FactoryInputInventorySlot
                    : s instanceof mekanism.common.inventory.slot.InputInventorySlot).findFirst().orElseThrow();
            String id = factory ? "oxygen" : "hydrogen_chloride";
            var task = factory ? oxygen : chloride;
            input.setStack(ingredient);
            tank.setStack(gas(id, 8));
            energy.setEnergy(energy.getMaxEnergy());
            long[] supplied = {8};
            long[] stalled = {0};
            test.runAfterDelay(45, () -> {
                stalled[0] = supplied[0] - tank.getStored();
                test.assertTrue(stalled[0] > 0 && owner.getProgress(task) == stalled[0] && input.getCount() == 1,
                        "Partial debit=" + stalled[0] + " credit=" + owner.getProgress(task));
                energy.setEnergy(0);
                tank.setStack(gas(id, 180));
                supplied[0] += 180 - (8 - stalled[0]);
            });
            test.runAfterDelay(70, () -> {
                test.assertTrue(tank.getStored() == 180 && owner.getProgress(task) == stalled[0], "Idle refill credited");
                energy.setEnergy(energy.getMaxEnergy());
            });
            for (int tick = 110; tick < 320; tick += 40) test.runAfterDelay(tick, () -> {
                supplied[0] += 180 - tank.getStored();
                tank.setStack(gas(id, 180));
                energy.setEnergy(energy.getMaxEnergy());
            });
            test.runAfterDelay(345, () -> {
                long spent = supplied[0] - tank.getStored();
                System.out.println("ORE_ASSIST " + id + " partial=" + stalled[0] + " spent=" + spent
                        + " team=" + owner.getProgress(task) + " wrong=" + owner.getProgress(wrong) + " rival=" + rival.getProgress(task));
                test.assertTrue(input.isEmpty() && spent > stalled[0] && owner.getProgress(task) == spent
                        && owner.getProgress(wrong) == 0 && rival.getProgress(task) == 0, "Incorrect assisted debit");
                var output = take(slots, factory ? "mekanism:clump_iron" : "mekanism:shard_iron");
                if (factory) processStage(test, 0, output, this);
                else assisted(output, true);
            });
        }

        private void finish() {
            System.out.println("ORE_CHAIN cleanLeft=" + washer.outputTank.getStored() + " products=" + owner.getProgress(products)
                    + " standalone=" + owner.getProgress(machines) + " factory=" + owner.getProgress(factories));
            test.assertTrue(washer.outputTank.getStored() == 800 && owner.getProgress(products) == 6
                    && owner.getProgress(machines) == 4 && owner.getProgress(factories) == 1
                    && tasks.stream().allMatch(task -> rival.getProgress(task) == 0), "Ore task totals mismatch");
            link(test, owner.getTeamId(), null);
            tasks.forEach(Task::deleteSelf);
            test.succeed();
        }
    }

    private static void processStage(GameTestHelper test, int stage, ItemStack ingredient, IronTrial trial) {
        String[] products = {"mekanism:dirty_dust_iron", "mekanism:dust_iron", "minecraft:iron_ingot"};
        BlockPos pos = new BlockPos(stage, 1, 1);
        test.setBlock(pos, switch (stage) {
            case 0 -> MekanismBlocks.CRUSHER.defaultState();
            case 1 -> MekanismBlocks.ENRICHMENT_CHAMBER.defaultState();
            default -> MekanismBlocks.ENERGIZED_SMELTER.defaultState();
        });
        mekanism.common.tile.prefab.TileEntityElectricMachine machine = test.getBlockEntity(pos);
        chain = machine;
        trial.select(machine);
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
                trial.finish();
            } else processStage(test, stage + 1, next, trial);
        });
    }

    private static BlockEntity oxidizer, crystal, spsSource;
    private static long spsProduced, spsUsed;
    private static long produced, consumed, itemYield, ironYield;

    public static void quantity(BlockEntity source, ResourceLocation id, ItemStack input, ItemStack output,
                                String chemical, long amount) {
        if (source == importer && id.equals(ItemTransit.IMPORT) && output.is(Items.BREAD)) imported += amount;
        if (source == exporter && id.equals(ItemTransit.EXPORT) && output.is(Items.BREAD)) exported += amount;
        if (source == lastPipe && id.equals(ItemTransit.DELIVERY) && output.is(Items.BREAD)) delivered += amount;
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
        var file = ServerQuestFile.INSTANCE;
        var chapter = new Chapter(726602, file, new ChapterGroup(726603, file));
        var source = new Quest(726601, chapter);
        var child = new Quest(726604, chapter);
        var settings = new net.minecraft.nbt.CompoundTag();
        settings.putString("dependency_requirement", "one_started");
        child.readData(settings, test.getLevel().registryAccess());
        child.addDependency(source);
        var team = file.getOrCreateTeamData(UUID.randomUUID());
        link(test, team.getTeamId(), cr);
        link(test, team.getTeamId(), ox);
        var consumedTask = transitTask(test, source, 726605, ResourceLocation.parse("questweft_mekanism:chemical_consumption"),
                "mekanism:clean_iron", 500);
        var product = ResourceLocation.parse("questweft:item_production");
        var blocked = transitTask(test, child, 726606, product, "mekanism:crystal_iron");
        var open = transitTask(test, new Quest(726607, chapter), 726608, product, "mekanism:crystal_iron");
        var carbon = transitTask(test, new Quest(726609, chapter), 726610,
                ResourceLocation.parse("questweft_mekanism:chemical_production"), "mekanism:carbon");
        var anyChemical = transitTask(test, new Quest(726611, chapter), 726612,
                ResourceLocation.parse("questweft_mekanism:chemical_production"), "");
        dev.nstut.questweft.api.Processing.record(ox, "questweft_mekanism:chemical_production", new Object(), null,
                new ItemStack(Items.COAL), new ItemStack(Items.DIAMOND));
        test.assertTrue(team.getProgress(anyChemical) == 0, "Item callback credited as chemical production");
        test.assertTrue(!team.canStartTasks(child), "Crystallizer dependency started early");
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
            System.out.println("CHEMICAL_STARTED carbon=" + team.getProgress(carbon) + " consumed=" + team.getProgress(consumedTask)
                    + " open=" + team.getProgress(open) + " dependent=" + team.getProgress(blocked) + " unlocked=" + team.canStartTasks(child));
            test.assertTrue(team.getProgress(anyChemical) == 10, "Expected exactly 10 mB per successful oxidation");
            System.out.println("CHEMICAL_GUARD item=0 nativeMB=" + team.getProgress(anyChemical));
            test.assertTrue(team.getProgress(consumedTask) == 200 && team.getProgress(carbon) == 10 && team.canStartTasks(child)
                    && team.getProgress(open) == 1 && team.getProgress(blocked) == 0, "Crystallizer unlocked and credited its own product");
            cr.inputTank.setStack(new mekanism.api.chemical.ChemicalStack(clean, 200));
            cr.getEnergyContainer().setEnergy(cr.getEnergyContainer().getMaxEnergy());
        });
        test.runAfterDelay(delay + 45 + cr.getTicksRequired(), () -> {
            test.assertTrue(team.getProgress(consumedTask) == 400 && team.getProgress(open) == 2
                    && team.getProgress(blocked) == 1 && output.getCount() == 1, "Second crystallization missed");
            System.out.println("CHEMICAL_NEXT consumed=400 open=2 dependent=1");
            link(test, team.getTeamId(), null);
            for (var task : java.util.List.of(blocked, open, carbon, consumedTask, anyChemical)) task.deleteSelf();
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

    private static Task transitTask(GameTestHelper test, Quest quest, long id, ResourceLocation kind, String output) {
        return transitTask(test, quest, id, kind, output, 100000000);
    }

    private static Task transitTask(GameTestHelper test, Quest quest, long id, ResourceLocation kind, String output, long count) {
        Task task = TaskTypes.TYPES.get(kind).createTask(id, quest);
        var settings = new net.minecraft.nbt.CompoundTag();
        settings.putString("scope", "LINKED");
        settings.putString("output", output);
        settings.putLong("count", count);
        task.readData(settings, test.getLevel().registryAccess());
        task.onCreated();
        return task;
    }

    // Equivalent to the operator link action, isolated from the production API.
    static void link(GameTestHelper test, UUID team, BlockEntity machine) {
        try {
            var type = Class.forName("dev.nstut.questweft.Bindings");
            var of = type.getDeclaredMethod("of", net.minecraft.server.MinecraftServer.class);
            var change = type.getDeclaredMethod(machine == null ? "bind" : "add", UUID.class, BlockEntity.class);
            of.setAccessible(true);
            change.setAccessible(true);
            test.assertTrue((boolean) change.invoke(of.invoke(null, test.getLevel().getServer()), team, machine), "Link rejected");
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @GameTest(template = "matrix", timeoutTicks = 240)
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
            var drive = first.getDriveSlots().getFirst();
            drive.setStack(new ItemStack(mekanism.common.registries.MekanismItems.BASE_QIO_DRIVE.get()));
            var stock = (mekanism.common.content.qio.QIOFrequency) identity("qio_stock", second);
            ItemStack sample = new ItemStack(Items.IRON_INGOT);
            test.assertTrue(stock.getAllDrives().size() == 1 && stock.getTotalItemCountCapacity() > 0, "QIO drive not registered");
            test.assertTrue(stock.massInsert(sample, 64, Action.SIMULATE) == 64 && stock.getTotalItemCount() == 0,
                    "Simulated QIO insertion mutated stock");
            test.assertTrue(stock.massInsert(sample, 64, Action.EXECUTE) == 64 &&
                    stock.massExtract(sample, 10, Action.EXECUTE) == 10 && stock.getTotalItemCount() == 54, "QIO item balance");
            var removed = drive.extractItem(1, Action.EXECUTE, AutomationType.MANUAL);
            test.assertTrue(!removed.isEmpty() && stock.getTotalItemCount() == 0 && stock.getAllDrives().isEmpty(), "Stale removed QIO drive");
            drive.setStack(removed);
            test.assertTrue(stock.getTotalItemCount() == 54, "Reinstalled QIO drive lost or duplicated stock");
            System.out.println("Questweft QIO drive removal and restoration passed");
            second.setFrequency(FrequencyType.QIO, distinct, other);
            test.assertTrue(identity("qio_stock", second) != null && identity("qio_stock", first) != identity("qio_stock", second),
                    "Independent private frequencies with the same name merged");
            first.removeFrequency(FrequencyType.QIO, shared, owner);
            test.assertTrue(identity("qio_stock", first) == null, "Removed QIO frequency still available");
        } finally {
            first.removeFrequency(FrequencyType.QIO, shared, owner);
            second.removeFrequency(FrequencyType.QIO, distinct, other);
        }
        // Use a new frequency and empty drive for actual importer/exporter ticks.
        var route = new FrequencyIdentity("QuestweftRoute", SecurityMode.PRIVATE, owner);
        first.getDriveSlots().getFirst().setStack(ItemStack.EMPTY);
        first.setFrequency(FrequencyType.QIO, route, owner);
        first.getDriveSlots().getFirst().setStack(new ItemStack(mekanism.common.registries.MekanismItems.BASE_QIO_DRIVE.get()));
        var stock = (mekanism.common.content.qio.QIOFrequency) identity("qio_stock", first);
        var from = new BlockPos(0, 1, 0);
        var via = new BlockPos(1, 1, 2);
        test.setBlock(from, Blocks.BARREL);
        test.setBlock(via, Blocks.BARREL);
        net.minecraft.world.Container source = (net.minecraft.world.Container) test.getBlockEntity(from);
        net.minecraft.world.Container sink = (net.minecraft.world.Container) test.getBlockEntity(via);
        source.setItem(0, new ItemStack(Items.BREAD, 9));
        for (int n = 0; n < sink.getContainerSize(); n++) sink.setItem(n, new ItemStack(Items.STONE, 64));
        test.setBlock(from.east(), mekanism.common.block.attribute.Attribute.setFacing(
                MekanismBlocks.QIO_IMPORTER.defaultState(), net.minecraft.core.Direction.EAST));
        test.setBlock(via.west(), mekanism.common.block.attribute.Attribute.setFacing(
                MekanismBlocks.QIO_EXPORTER.defaultState(), net.minecraft.core.Direction.WEST));
        mekanism.common.tile.qio.TileEntityQIOImporter in = test.getBlockEntity(from.east());
        mekanism.common.tile.qio.TileEntityQIOExporter out = test.getBlockEntity(via.west());
        importer = in;
        exporter = out;
        imported = exported = delivered = 0;
        var file = ServerQuestFile.INSTANCE;
        var quest = new Quest(726101, new Chapter(726102, file, new ChapterGroup(726103, file)));
        var importTask = transitTask(test, quest, 726104, ItemTransit.IMPORT, "minecraft:bread");
        var exportTask = transitTask(test, quest, 726105, ItemTransit.EXPORT, "minecraft:bread");
        var delivery = transitTask(test, quest, 726106, ItemTransit.DELIVERY, "minecraft:bread");
        var mismatch = transitTask(test, quest, 726107, ItemTransit.DELIVERY, "minecraft:iron_ingot");
        var team = file.getOrCreateTeamData(UUID.randomUUID());
        var rival = file.getOrCreateTeamData(UUID.randomUUID());
        link(test, team.getTeamId(), in);
        link(test, team.getTeamId(), out);
        in.setFrequency(FrequencyType.QIO, route, owner);
        out.setFrequency(FrequencyType.QIO, route, owner);
        out.toggleExportWithoutFilter();
        test.runAtTickTime(35, () -> {
            test.assertTrue(source.isEmpty() && stock.getTotalItemCount() == 9 && imported == 9 && exported == 0
                            && team.getProgress(importTask) == 9 && team.getProgress(exportTask) == 0,
                    "Blocked QIO export, stock=" + stock.getTotalItemCount() + " in=" + imported + " out=" + exported);
            sink.setItem(0, new ItemStack(Items.BREAD, 61));
        });
        test.runAtTickTime(65, () -> {
            test.assertTrue(sink.getItem(0).getCount() == 64 && stock.getTotalItemCount() == 6 && exported == 3
                            && team.getProgress(exportTask) == 3 && team.getProgress(delivery) == 0,
                    "Partial QIO acceptance " + exported);
            sink.clearContent();
            test.setBlock(via.east(), Blocks.BARREL);
            test.setBlock(via, MekanismBlocks.BASIC_LOGISTICAL_TRANSPORTER.defaultState());
            lastPipe = test.getBlockEntity(via);
            link(test, team.getTeamId(), lastPipe);
        });
        test.runAtTickTime(175, () -> {
            net.minecraft.world.Container target = (net.minecraft.world.Container) test.getBlockEntity(via.east());
            test.assertTrue(target.countItem(Items.BREAD) == 6 && stock.getTotalItemCount() == 0
                            && imported == 9 && exported == 9 && delivered == 6,
                    "QIO retry mismatch in=" + imported + " out=" + exported + " final=" + delivered);
            test.assertTrue(team.getProgress(importTask) == 9 && team.getProgress(exportTask) == 9
                    && team.getProgress(delivery) == 6 && team.getProgress(mismatch) == 0
                    && rival.getProgress(importTask) + rival.getProgress(exportTask) + rival.getProgress(delivery) == 0,
                    "Ledger inflated, wrong item or wrong team");
            System.out.println("QIO_ROUTE blocked=0 partial=3 imported=" + imported + " exported=" + exported
                    + " delivered=" + delivered + " destination=" + target.countItem(Items.BREAD)
                    + " team=9/9/6 wrong=0 rival=0");
            link(test, team.getTeamId(), null);
            for (var task : new Task[]{importTask, exportTask, delivery, mismatch}) task.deleteSelf();
            first.removeFrequency(FrequencyType.QIO, route, owner);
            importer = exporter = lastPipe = null;
            test.succeed();
        });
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
            var storage = matrix.getEnergyContainer();
            test.assertTrue(storage.insert(8192, Action.SIMULATE, AutomationType.EXTERNAL) == 0 && matrix.getEnergy() == 0,
                    "Simulated matrix charge mutated storage");
            test.assertTrue(storage.insert(8192, Action.EXECUTE, AutomationType.EXTERNAL) == 0, "Matrix rejected input");
        });
        test.runAfterDelay(43, () -> {
            var matrix = second.getMultiblock();
            test.assertTrue(matrix.getEnergy() == 8192, "Second port missed stored energy");
            test.assertTrue(matrix.getEnergyContainer().extract(3072, Action.EXECUTE, AutomationType.EXTERNAL) == 3072,
                    "Matrix did not supply energy");
        });
        test.runAfterDelay(46, () -> {
            test.assertTrue(first.getMultiblock().getEnergy() == 5120, "Matrix energy imbalance");
            System.out.println("Questweft matrix charge and discharge passed");
            test.setBlock(frame, Blocks.AIR);
        });
        test.runAfterDelay(80, () -> {
            for (String metric : new String[]{"matrix_capacity", "matrix_cells", "matrix_providers", "matrix_transfer", "matrix_energy"}) {
                var broken = Metrics.inspect(() -> identity(metric, first));
                test.assertTrue(broken.value() == null && broken.reason() == Metrics.Failure.STRUCTURE,
                        "Dismantled matrix was not identified for " + metric);
            }
            test.assertTrue(QuestweftMekanism.energyStored(second, "") == -1, "Stale matrix energy");
            test.setBlock(frame, MekanismBlocks.INDUCTION_CASING.defaultState());
        });
        test.runAfterDelay(125, () -> {
            var repaired = Metrics.inspect(() -> identity("matrix_cells", first));
            test.assertTrue(repaired.value() != null && repaired.reason() == Metrics.Failure.UNKNOWN,
                    "Matrix diagnostics persisted after repair");
            test.succeed();
        });
    }

    @GameTest(template = "matrix", timeoutTicks = 805)
    public static void chemicalStorage(GameTestHelper test) {
        BlockPos pos = new BlockPos(1, 1, 1);
        test.setBlock(pos, MekanismBlocks.BASIC_CHEMICAL_TANK.defaultState());
        TileEntityChemicalTank tank = test.getBlockEntity(pos);
        var metric = ResourceLocation.parse("questweft_mekanism:chemical_stock");
        var choices = dev.nstut.questweft.api.EditorRules.choices(metric);
        test.assertTrue(choices.containsKey("mekanism:hydrogen") && choices.containsKey("mekanism:oxygen")
                        && !choices.containsKey(mekanism.api.MekanismAPI.EMPTY_CHEMICAL_KEY.location().toString())
                        && !choices.containsKey("minecraft:bread") && !choices.containsKey("")
                        && !dev.nstut.questweft.api.EditorRules.forMetric(metric).problem("").isEmpty(),
                "Chemical catalog contains empty or unsupported entries");
        System.out.println("CHEMICAL_CHOICES count=" + choices.size() + " hydrogen=1 oxygen=1 empty=0 item=0");
        test.assertTrue(identity("chemical_stock", tank) == tank, "Standalone tank should remain local");
        test.assertTrue(QuestweftMekanism.chemicalStock(tank, "mekanism:hydrogen") == 0, "Empty tank unavailable");
        tank.getChemicalTank().setStack(MekanismChemicals.HYDROGEN.asStack(1234));
        test.assertTrue(QuestweftMekanism.chemicalStock(tank, "mekanism:hydrogen") == 1234, "Wrong hydrogen amount");
        test.assertTrue(QuestweftMekanism.chemicalStock(tank, "mekanism:oxygen") == 0, "Chemical filter ignored");
        var invalid = Metrics.inspect(() -> QuestweftMekanism.chemicalStock(tank, "questweft:missing"));
        test.assertTrue(invalid.value() == -1 && invalid.reason() == Metrics.Failure.FILTER, "Unknown ID treated as zero");
        tank.getChemicalTank().setStack(MekanismChemicals.OXYGEN.asStack(10));
        test.assertTrue(QuestweftMekanism.chemicalStock(tank, "mekanism:hydrogen") == 0, "Stale tank reading");
        test.setBlock(pos, MekanismBlocks.DIGITAL_MINER.defaultState());
        test.setBlock(pos.below(), Blocks.GOLD_BLOCK);
        test.setBlock(pos.below().east(), Blocks.GOLD_BLOCK);
        test.setBlock(pos.below().west(), Blocks.IRON_BLOCK);
        mekanism.common.tile.machine.TileEntityDigitalMiner miner = test.getBlockEntity(pos);
        var file = ServerQuestFile.INSTANCE;
        var quest = new Quest(726201, new Chapter(726202, file, new ChapterGroup(726203, file)));
        var output = transitTask(test, quest, 726204, ItemTransit.MINED, "minecraft:gold_block");
        var wrong = transitTask(test, quest, 726205, ItemTransit.MINED, "minecraft:iron_block");
        var team = file.getOrCreateTeamData(UUID.randomUUID());
        var rival = file.getOrCreateTeamData(UUID.randomUUID());
        link(test, team.getTeamId(), miner);
        var filter = new mekanism.common.content.miner.MinerItemStackFilter();
        filter.setItemStack(new ItemStack(Items.GOLD_BLOCK));
        miner.getFilterManager().addFilter(filter);
        var slots = miner.getInventorySlots(null).stream()
                .filter(slot -> !(slot instanceof mekanism.common.inventory.slot.EnergyInventorySlot)).toList();
        test.assertTrue(slots.size() == 27, "Expected 27 miner output slots");
        slots.forEach(slot -> slot.setStack(new ItemStack(Items.STONE, 64)));
        int y = test.absolutePos(pos.below()).getY();
        test.runAtTickTime(5, () -> {
            miner.setRadiusFromPacket(1);
            miner.setMinYFromPacket(y);
            miner.setMaxYFromPacket(y);
            miner.start();
        });
        var energy = miner.getEnergyContainer();
        test.runAtTickTime(55, () -> {
            test.assertTrue(miner.getToMine() == 2 && team.getProgress(output) == 0 && energy.getEnergy() == 0,
                    "Unpowered scan found " + miner.getToMine());
            energy.setEnergy(energy.getMaxEnergy());
        });
        test.runAtTickTime(160, () -> {
            test.assertTrue(miner.getToMine() == 2 && team.getProgress(output) == 0 && energy.getEnergy() < energy.getMaxEnergy(),
                    "Full miner output advanced");
            slots.getFirst().setStack(ItemStack.EMPTY);
            energy.setEnergy(energy.getMaxEnergy());
        });
        // The internal buffer cannot run two complete mining intervals at this cost.
        test.runAtTickTime(225, () -> energy.setEnergy(energy.getMaxEnergy()));
        test.runAtTickTime(290, () -> energy.setEnergy(energy.getMaxEnergy()));
        test.runAtTickTime(430, () -> {
            long gold = slots.stream().filter(slot -> slot.getStack().is(Items.GOLD_BLOCK)).mapToLong(s -> s.getCount()).sum();
            test.assertTrue(gold == 2 && miner.getToMine() == 0 && team.getProgress(output) == 2
                            && team.getProgress(wrong) == 0 && rival.getProgress(output) == 0
                            && test.getBlockState(pos.below()).isAir() && test.getBlockState(pos.below().east()).isAir()
                            && test.getBlockState(pos.below().west()).is(Blocks.IRON_BLOCK),
                    "Miner mismatch pending=" + miner.getToMine() + " inventory=" + gold + " ledger=" + team.getProgress(output));
            System.out.println("DIGITAL_MINER scan=2 unpowered=0 full=0 mined=" + gold
                    + " team=" + team.getProgress(output) + " wrong=0 rival=0");
            output.deleteSelf();
            wrong.deleteSelf();
            miner.reset();
            // Vanilla potted dandelions drop two distinct stacks per block.
            var pots = new mekanism.common.content.miner.MinerTagFilter();
            pots.setTagName("minecraft:flower_pots");
            miner.getFilterManager().addFilter(pots);
            for (var place : java.util.List.of(pos.below(), pos.below().east())) {
                test.setBlock(place.below(), Blocks.STONE);
                test.setBlock(place, Blocks.POTTED_DANDELION);
            }
            slots.stream().skip(1).forEach(slot -> slot.setStack(ItemStack.EMPTY));
            var sequence = new Quest(726206, quest.getChapter());
            var settings = new net.minecraft.nbt.CompoundTag();
            settings.putBoolean("require_sequential_tasks", true);
            sequence.readData(settings, test.getLevel().registryAccess());
            var flower = transitTask(test, sequence, 726207, ItemTransit.MINED, "", 1);
            var dependent = transitTask(test, sequence, 726208, ItemTransit.MINED, "");
            var open = transitTask(test, quest, 726209, ItemTransit.MINED, "");
            var filtered = transitTask(test, quest, 726210, ItemTransit.MINED, "minecraft:dandelion");
            energy.setEnergy(energy.getMaxEnergy());
            miner.start();
            for (int tick = 450; tick <= 750; tick += 25)
                test.runAtTickTime(tick, () -> energy.setEnergy(energy.getMaxEnergy()));
            test.runAtTickTime(780, () -> {
                long flowers = slots.stream().filter(slot -> slot.getStack().is(Items.DANDELION)).mapToLong(s -> s.getCount()).sum();
                long containers = slots.stream().filter(slot -> slot.getStack().is(Items.FLOWER_POT)).mapToLong(s -> s.getCount()).sum();
                System.out.println("MINER_BATCH flowers=" + flowers + " pots=" + containers + " open=" + team.getProgress(open)
                        + " dependent=" + team.getProgress(dependent) + " filtered=" + team.getProgress(filtered)
                        + " pending=" + miner.getToMine());
                test.assertTrue(miner.getToMine() == 0 && flowers == 2 && containers == 2 && team.getProgress(flower) == 1
                        && team.getProgress(dependent) == 2 && team.getProgress(open) == 4 && team.getProgress(filtered) == 2
                        && rival.getProgress(open) == 0, "One block must not advance its newly unlocked dependent");
                link(test, team.getTeamId(), null);
                dependent.deleteSelf();
                flower.deleteSelf();
                open.deleteSelf();
                filtered.deleteSelf();
                test.succeed();
            });
        });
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
        var file = ServerQuestFile.INSTANCE;
        var quest = new Quest(726501, new Chapter(726502, file, new ChapterGroup(726503, file)));
        var settings = new net.minecraft.nbt.CompoundTag();
        settings.putBoolean("require_sequential_tasks", true);
        quest.readData(settings, test.getLevel().registryAccess());
        var team = file.getOrCreateTeamData(UUID.randomUUID());
        link(test, team.getTeamId(), smelter);
        var conversion = mekanism.api.energy.IEnergyConversionHelper.INSTANCE.feConversion();
        long target = conversion.isEnabled() ? conversion.convertTo(energy.getEnergyPerTick()) * smelter.getTicksRequired() : 0;
        var spent = transitTask(test, quest, 726504, ResourceLocation.parse("questweft:energy_consumption"), "", Math.max(1, target));
        var locked = transitTask(test, quest, 726505, ResourceLocation.parse(FactoryOperation.MACHINE_TASK), "");
        var open = transitTask(test, new Quest(726506, quest.getChapter()), 726507, ResourceLocation.parse(FactoryOperation.MACHINE_TASK), "");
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
            test.assertTrue(team.getProgress(spent) == target && team.getProgress(locked) == 0 && team.getProgress(open) == 1,
                    "Unexpected smelter debit " + team.getProgress(spent) + "/" + target + " locked=" + team.getProgress(locked)
                            + " open=" + team.getProgress(open));
            System.out.println("SMELTER_UNLOCK finalFE=" + target + " dependent=0 open=1");
            link(test, team.getTeamId(), null);
            locked.deleteSelf();
            spent.deleteSelf();
            open.deleteSelf();
            standalone = null;
            test.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void parallelSmelting(GameTestHelper test) {
        var id = ResourceLocation.parse("questweft_mekanism:factory_lanes");
        test.assertTrue(TaskTypes.TYPES.containsKey(id), "Missing FTB factory task");
        boolean generators = ModList.get().isLoaded("mekanismgenerators");
        for (String name : QuestweftMekanism.GENERATOR_TASKS) {
            var key = ResourceLocation.parse("questweft_mekanism:" + name);
            var fallback = dev.nstut.questweft.UnavailableTask.fallback(key.toString());
            test.assertTrue(TaskTypes.TYPES.containsKey(key) == generators && (fallback == null) == generators,
                    "Generators task registration mismatch for " + key);
            if (fallback != null) {
                var file = ServerQuestFile.INSTANCE;
                var quest = new Quest(726401, new Chapter(726402, file, new ChapterGroup(726403, file)));
                var task = fallback.createTask(726404, quest);
                var original = new net.minecraft.nbt.CompoundTag();
                original.putString("type", key.toString());
                original.putLong("count", 12345);
                original.putString("scope", "AREA");
                task.readData(original, test.getLevel().registryAccess());
                var restored = new net.minecraft.nbt.CompoundTag();
                task.writeData(restored, test.getLevel().registryAccess());
                test.assertTrue(key.toString().equals(restored.getString("type")) && restored.getLong("count") == 12345
                        && restored.getString("scope").equals("AREA"), "Lost optional task data for " + key);
            }
        }
        test.assertTrue(dev.nstut.questweft.UnavailableTask.fallback("questweft_mekanism:typo") == null, "Accepted typo");
        System.out.println("GENERATOR_TASKS loaded=" + generators + " checked=" + QuestweftMekanism.GENERATOR_TASKS.size());

        BlockPos pos = new BlockPos(1, 1, 1);
        test.setBlock(pos, MekanismBlocks.getFactory(FactoryTier.BASIC, FactoryType.SMELTING).defaultState());
        TileEntityFactory<?> factory = test.getBlockEntity(pos);
        observed = factory;
        operations.clear();
        calls = 0;
        var energy = factory.getEnergyContainer();
        var file = ServerQuestFile.INSTANCE;
        var quest = new Quest(726301, new Chapter(726302, file, new ChapterGroup(726303, file)));
        var spent = transitTask(test, quest, 726304, ResourceLocation.parse("questweft:energy_consumption"), "");
        var team = file.getOrCreateTeamData(UUID.randomUUID());
        var rival = file.getOrCreateTeamData(UUID.randomUUID());
        link(test, team.getTeamId(), factory);
        var conversion = mekanism.api.energy.IEnergyConversionHelper.INSTANCE.feConversion();
        var sequence = new Quest(726305, quest.getChapter());
        var settings = new net.minecraft.nbt.CompoundTag();
        settings.putBoolean("require_sequential_tasks", true);
        sequence.readData(settings, test.getLevel().registryAccess());
        var product = ResourceLocation.parse("questweft:item_production");
        var first = transitTask(test, sequence, 726306, ResourceLocation.parse(FactoryOperation.TASK), "", 1);
        var locked = transitTask(test, sequence, 726307, product, "minecraft:iron_ingot");
        var open = transitTask(test, quest, 726308, product, "minecraft:iron_ingot");
        long[] debits = new long[1];
        energy.setEnergy(energy.getMaxEnergy());
        test.assertTrue(QuestweftMekanism.energyStored(factory, "") == energy.getEnergy(), "Wrong initial joules");
        if (factory.isSorting()) factory.toggleSorting();
        factory.getInventorySlots(null).stream().filter(FactoryInputInventorySlot.class::isInstance).limit(2)
                .forEach(slot -> slot.setStack(new ItemStack(Items.RAW_IRON, 1)));

        test.runAfterDelay(10, () -> {
            test.assertTrue(QuestweftMekanism.factoryLanes(factory, "") == 2, "Expected two processing lanes");
            test.assertTrue(QuestweftMekanism.factoryLanes(factory, "minecraft:furnace") == -1, "Block filter ignored");
            test.assertTrue(factory.getLastUsage() > 0, "Running factory consumed no energy");
            debits[0] = energy.getMaxEnergy() - energy.getEnergy();
            energy.setEnergy(0);
        });
        test.runAfterDelay(15, () -> {
            test.assertTrue(QuestweftMekanism.factoryLanes(factory, "") == 0, "Stalled lanes counted");
            test.assertTrue(factory.getLastUsage() == 0, "Power loss did not stop consumption");
            test.assertTrue(calls == 0, "Stalled lanes reported operations");
            long expected = conversion.isEnabled() ? debits[0] / energy.getEnergyPerTick()
                    * conversion.convertTo(energy.getEnergyPerTick()) : 0;
            test.assertTrue(team.getProgress(spent) == expected, "External drain counted as recipe energy");
            energy.setEnergy(energy.getMaxEnergy());
        });
        test.runAfterDelay(15L + factory.getTicksRequired() + 10, () -> {
            int ingots = factory.getInventorySlots(null).stream().filter(slot -> slot.getStack().is(Items.IRON_INGOT))
                    .mapToInt(slot -> slot.getCount()).sum();
            test.assertTrue(ingots == 2, "Expected one ingot per lane");
            test.assertTrue(calls == 2 && operations.size() == 2, "Expected two distinct committed operations");
            long joules = debits[0] + energy.getMaxEnergy() - energy.getEnergy();
            long lane = energy.getEnergyPerTick();
            long expected = conversion.isEnabled() ? joules / lane * conversion.convertTo(lane) : 0;
            test.assertTrue(joules > 0 && joules % lane == 0 && team.getProgress(spent) == expected
                    && rival.getProgress(spent) == 0, "Factory consumption " + team.getProgress(spent) + "/" + expected);
            System.out.println("FACTORY_ENERGY joules=" + joules + " laneJ=" + lane + " feEnabled=" + conversion.isEnabled()
                    + " ratio=" + conversion.getConversion() + " creditedFE=" + team.getProgress(spent) + " rival=0");
            link(test, team.getTeamId(), null);
            test.assertTrue(team.getProgress(first) == 1 && team.getProgress(open) == 2 && team.getProgress(locked) == 1,
                    "Expected only second simultaneous lane to advance the dependent task");
            System.out.println("FACTORY_UNLOCK first=1 open=2 dependent=1");
            open.deleteSelf();
            locked.deleteSelf();
            first.deleteSelf();
            spent.deleteSelf();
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

    private static Task chemicalTask(GameTestHelper test, Quest quest, long id, ResourceLocation kind, String output, String input) {
        var registry = test.getLevel().registryAccess();
        var task = TaskTypes.TYPES.get(kind).createTask(id, quest);
        var settings = new net.minecraft.nbt.CompoundTag();
        settings.putString("scope", "LINKED");
        settings.putString("recipe", "test:stale_recipe");
        settings.putString("input", input.isEmpty() ? "minecraft:bread" : input);
        settings.putString("output", output);
        settings.putLong("count", 1000);
        task.readData(settings, registry);
        var saved = new net.minecraft.nbt.CompoundTag();
        task.writeData(saved, registry);
        test.assertTrue(dev.nstut.questweft.api.Processing.chemical(kind)
                && dev.nstut.questweft.api.Processing.chemicalInput(kind) == !input.isEmpty()
                && saved.getString("recipe").isEmpty() && saved.getString("input").equals(input)
                && saved.getString("output").equals(output), "Invalid chemical filter migration for " + kind);
        task.onCreated();
        return task;
    }

    private static BlockEntity infuser, infusionFactory;
    private static int infusions, factoryInfusions, alloys;

    @GameTest(template = "empty", timeoutTicks = 1050)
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
        var file = ServerQuestFile.INSTANCE;
        var quest = new Quest(726701, new Chapter(726702, file, new ChapterGroup(726703, file)));
        var owner = file.getOrCreateTeamData(UUID.randomUUID());
        var rival = file.getOrCreateTeamData(UUID.randomUUID());
        link(test, owner.getTeamId(), machine);
        link(test, owner.getTeamId(), factory);
        var infusion = chemicalTask(test, quest, 726704, ChemicalEvents.INFUSE, "mekanism:redstone", "minecraft:copper_ingot");
        var mistaken = transitTask(test, quest, 726705, ChemicalEvents.INFUSE, "mekanism:carbon");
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
            test.assertTrue(owner.getProgress(infusion) == 30 && owner.getProgress(mistaken) == 0
                    && rival.getProgress(infusion) == 0, "Infusion debits=" + owner.getProgress(infusion));
            System.out.println("INFUSION standalone=10 factory=20 team=30 wrong=0 rival=0");
            infuser = infusionFactory = null;
            link(test, owner.getTeamId(), null);
            infusion.deleteSelf();
            mistaken.deleteSelf();
            test.setBlock(left, MekanismBlocks.PIGMENT_EXTRACTOR.defaultState());
            test.setBlock(right, MekanismBlocks.PAINTING_MACHINE.defaultState());
            var middle = left.east();
            test.setBlock(middle, MekanismBlocks.CHEMICAL_WASHER.defaultState());
            mekanism.common.tile.machine.TileEntityPigmentExtractor extractor = test.getBlockEntity(left);
            mekanism.common.tile.machine.TileEntityPaintingMachine painter = test.getBlockEntity(right);
            mekanism.common.tile.machine.TileEntityChemicalWasher washer = test.getBlockEntity(middle);
            for (var source : java.util.List.of(extractor, painter, washer)) link(test, owner.getTeamId(), source);
            var extracted = chemicalTask(test, quest, 726706, ChemicalEvents.PIGMENT, "mekanism:red", "minecraft:red_dye");
            var painted = chemicalTask(test, quest, 726707, ChemicalEvents.PAINT, "mekanism:red", "minecraft:white_wool");
            var dirty = chemicalTask(test, quest, 726708, ChemicalEvents.WASH_INPUT, "mekanism:dirty_iron", "");
            var clean = chemicalTask(test, quest, 726709, ChemicalEvents.WASH_OUTPUT, "mekanism:clean_iron", "");
            var wrong = transitTask(test, quest, 726710, ChemicalEvents.WASH_OUTPUT, "mekanism:dirty_iron");
            var wool = transitTask(test, quest, 726711, ResourceLocation.parse("questweft:item_production"), "minecraft:red_wool");
            var wrongItem = chemicalTask(test, quest, 726712, ChemicalEvents.PIGMENT, "mekanism:red", "minecraft:bread");
            var tasks = java.util.List.of(extracted, painted, dirty, clean, wrong, wool, wrongItem);
            extractor.getInputSlot().setStack(new ItemStack(Items.RED_DYE));
            var material = mekanism.api.MekanismAPI.CHEMICAL_REGISTRY.getHolder(ResourceLocation.parse("mekanism:dirty_iron")).orElseThrow();
            washer.inputTank.setStack(new mekanism.api.chemical.ChemicalStack(material, 40));
            var water = net.minecraft.world.level.material.Fluids.WATER;
            washer.fluidTank.setStack(new net.neoforged.neoforge.fluids.FluidStack(water, 4));
            var input = painter.getInventorySlots(null).stream().filter(mekanism.common.inventory.slot.InputInventorySlot.class::isInstance)
                    .findFirst().orElseThrow();
            var output = painter.getInventorySlots(null).stream().filter(mekanism.common.inventory.slot.OutputInventorySlot.class::isInstance)
                    .findFirst().orElseThrow();
            input.setStack(new ItemStack(Items.WHITE_WOOL));
            test.runAfterDelay(10, () -> {
                test.assertTrue(tasks.stream().allMatch(task -> owner.getProgress(task) == 0), "Unpowered deposit counted");
                extractor.getEnergyContainer().setEnergy(extractor.getEnergyContainer().getMaxEnergy());
                washer.getEnergyContainer().setEnergy(washer.getEnergyContainer().getMaxEnergy());
                painter.getEnergyContainer().setEnergy(painter.getEnergyContainer().getMaxEnergy());
            });
            test.runAfterDelay(30, () -> {
                test.assertTrue(washer.inputTank.getStored() == 40 && washer.outputTank.isEmpty()
                        && owner.getProgress(dirty) == 0, "Four mB water should not allow washing");
                washer.fluidTank.setStack(new net.neoforged.neoforge.fluids.FluidStack(water, 200));
            });
            long transfer = extractor.getTicksRequired() + 50L;
            test.runAfterDelay(transfer, () -> {
                test.assertTrue(washer.inputTank.isEmpty() && washer.outputTank.getStored() == 40 && washer.fluidTank.isEmpty()
                        && owner.getProgress(clean) == 40 && owner.getProgress(dirty) == 40 && owner.getProgress(wrong) == 0,
                        "Slurry balance in=" + owner.getProgress(dirty) + " out=" + owner.getProgress(clean));
                test.assertTrue(extractor.pigmentTank.getStored() == 256 && owner.getProgress(extracted) == 256
                        && output.isEmpty() && owner.getProgress(painted) == 0, "Pigment extraction " + owner.getProgress(extracted));
                var pigment = extractor.pigmentTank.getStack().copy();
                extractor.pigmentTank.setEmpty();
                painter.pigmentTank.setStack(pigment);
                washer.outputTank.setEmpty();
            });
            test.runAfterDelay(transfer + painter.getTicksRequired() + 30, () -> {
                test.assertTrue(painter.pigmentTank.isEmpty() && output.getStack().is(Items.RED_WOOL)
                        && owner.getProgress(wool) == 1 && owner.getProgress(extracted) == 256 && owner.getProgress(painted) == 256
                        && owner.getProgress(clean) == 40 && owner.getProgress(wrongItem) == 0 && tasks.stream().allMatch(task -> rival.getProgress(task) == 0),
                        "Pigment painting product=" + output.getStack() + " spent=" + owner.getProgress(painted)
                                + " wool=" + owner.getProgress(wool));
                System.out.println("WASHER water=4/200 dirty=40 clean=40 wrong=0 rival=0");
                System.out.println("PIGMENT red=256 painted=256 wool=1 wrongItem=0 rival=0");
                link(test, owner.getTeamId(), null);
                tasks.forEach(Task::deleteSelf);
                test.succeed();
            });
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
