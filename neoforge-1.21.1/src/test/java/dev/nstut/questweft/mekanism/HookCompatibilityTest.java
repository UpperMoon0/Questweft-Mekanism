package dev.nstut.questweft.mekanism;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import static org.junit.jupiter.api.Assertions.*;

/** Check the actual binary used by this build without bootstrapping game registries. */
class HookCompatibilityTest {
    @Test void recipeEnergyRunsBeforeCommitAndAfterAvailability() throws IOException {
        var recipe = "mekanism/api/recipes/cache/CachedRecipe";
        assertEquals(java.util.List.of("calculateOperationsThisTick", "useEnergy", "finishProcessing"),
                calls(recipe, "process", "calculateOperationsThisTick", "useEnergy", "finishProcessing"));
        assertEquals(java.util.List.of("accept", "accept"), calls(recipe, "useEnergy", "accept"));
    }

    @Test void minerWritesDropsOnceAfterReplacement() throws IOException {
        var miner = "mekanism/common/tile/machine/TileEntityDigitalMiner";
        assertEquals(java.util.List.of("getDrops", "canInsert", "setReplace", "add", "tryAddOverflow"),
                calls(miner, "tryMineBlock", "getDrops", "canInsert", "setReplace", "add", "tryAddOverflow"));
        assertEquals(java.util.List.of("insertItem"), calls(miner, "add", "insertItem"));
        assertEquals(java.util.List.of(), calls(miner, "tryAddOverflow", "add"));
    }

    @Test void transferBoundariesMatchPinnedBinary() throws IOException {
        var source = "mekanism/common/tile/qio/TileEntityQIO";
        assertEquals(java.util.List.of("extractItem", "addItem", "extractItem"),
                calls(source + "Importer", "tryImport", "extractItem", "addItem"));
        assertEquals(java.util.List.of("insertItem", "insertUnchecked", "removeByType"),
                calls(source + "Exporter$EfficientEjector", "eject", "insertItem", "insertUnchecked", "removeByType"));
        var transport = inspect("mekanism/common/content/network/transmitter/LogisticalTransporterBase");
        var update = transport.methods.stream().filter(m -> m.name.equals("onUpdateServer")).findFirst().orElseThrow();
        assertEquals(1, Arrays.stream(update.instructions.toArray())
                .filter(i -> i instanceof MethodInsnNode call && call.name.equals("addToInventory")
                        && call.owner.equals("mekanism/common/lib/inventory/TransitRequest$SimpleTransitRequest")).count());
    }

    private java.util.List<String> calls(String type, String method, String... names) throws IOException {
        var target = inspect(type).methods.stream().filter(m -> m.name.equals(method)).findFirst().orElseThrow();
        return Arrays.stream(target.instructions.toArray()).filter(MethodInsnNode.class::isInstance)
                .map(i -> ((MethodInsnNode) i).name).filter(java.util.List.of(names)::contains).toList();
    }

    @Test void pipeAndTubeRatesReadTheCompletedDistributionPass() throws IOException {
        for (String type : new String[]{"FluidNetwork", "ChemicalNetwork"}) {
            ClassNode network = inspect("mekanism/common/content/network/" + type);
            String descriptor = type.equals("FluidNetwork") ? "()I" : "()J";
            assertTrue(network.methods.stream().anyMatch(m -> m.name.equals("getPrevTransferAmount")
                    && m.desc.equals(descriptor)), type);
            int emissions = 0;
            for (org.objectweb.asm.tree.MethodNode method : network.methods) {
                if (!method.name.equals("onUpdate")) continue;
                for (org.objectweb.asm.tree.AbstractInsnNode insn : method.instructions.toArray()) {
                    if (insn instanceof MethodInsnNode && ((MethodInsnNode)insn).name.equals("tickEmit")) emissions++;
                }
            }
            assertEquals(1, emissions, type);
        }
    }

    @Test void chemicalProcessingHasExactlyOneTransactionBoundary() throws IOException {
        for (String machine : new String[]{"ChemicalCrystallizer", "ChemicalOxidizer", "ChemicalWasher", "PigmentExtractor", "ChemicalDissolutionChamber"}) {
            String descriptor = machine.equals("ChemicalWasher") ? "(Lmekanism/api/energy/IEnergyContainer;)J" : "()Z";
            ClassNode tile = inspect("mekanism/common/tile/machine/TileEntity" + machine);
            int transactions = 0;
            for (org.objectweb.asm.tree.MethodNode method : tile.methods) {
                if (!method.name.equals("onUpdateServer")) continue;
                for (org.objectweb.asm.tree.AbstractInsnNode node : method.instructions.toArray()) {
                    if (!(node instanceof MethodInsnNode)) continue;
                    MethodInsnNode call = (MethodInsnNode)node;
                    if (call.owner.equals("mekanism/common/recipe/lookup/monitor/RecipeCacheLookupMonitor")
                            && call.name.equals("updateAndProcess") && call.desc.equals(descriptor)) transactions++;
                }
            }
            assertEquals(1, transactions, machine);
        }
    }

    @Test void spsTransactionMatchesPinnedImplementation() throws IOException {
        ClassNode sps = inspect("mekanism/common/content/sps/SPSMultiblockData");
        assertEquals(1, sps.methods.stream().filter(m -> m.name.equals("tick")).count());
        org.objectweb.asm.tree.MethodNode process = sps.methods.stream().filter(m -> m.name.equals("process") && m.desc.equals("(J)J"))
                .findFirst().get();
        java.util.List<String> calls = new java.util.ArrayList<>();
        for (org.objectweb.asm.tree.AbstractInsnNode insn : process.instructions.toArray()) {
            if (insn instanceof MethodInsnNode) calls.add(((MethodInsnNode)insn).name);
        }
        assertTrue(calls.indexOf("shrinkStack") >= 0);
        assertTrue(calls.indexOf("insert") > calls.indexOf("shrinkStack"));
    }

    @Test void matrixAndFrequencyReadingsMatchServerApi() throws IOException {
        ClassNode matrix = inspect("mekanism/common/content/matrix/MatrixMultiblockData");
        for (String method : new String[]{"getCellCount", "getProviderCount"}) {
            assertTrue(matrix.methods.stream().anyMatch(m -> m.name.equals(method) && m.desc.equals("()I")), method);
        }
        ClassNode qio = inspect("mekanism/common/content/qio/QIOFrequency");
        assertTrue(qio.methods.stream().anyMatch(m -> m.name.equals("getTotalItemTypes") && m.desc.equals("(Z)I")));
        assertTrue(qio.methods.stream().anyMatch(m -> m.name.equals("getTotalItemTypeCapacity") && m.desc.equals("()I")));
        assertTrue(qio.methods.stream().anyMatch(m -> m.name.equals("getAllDrives") && m.desc.equals("()Ljava/util/Collection;")));
    }

    @Test void chemicalUsageIsChargedAtOneOfTwoSites() throws IOException {
        assertEquals(java.util.List.of("useEnergy", "finishProcessing", "useResources"),
                calls("mekanism/api/recipes/cache/CachedRecipe", "process", "useEnergy", "finishProcessing", "useResources"));
    }

    @Test void hybridLaneCacheCommitsExactlyOnce() throws IOException {
        ClassNode cached = inspect("mekanism/api/recipes/cache/CachedRecipe");
        int commits = 0;
        for (org.objectweb.asm.tree.MethodNode method : cached.methods) {
            if (!method.name.equals("process") || !method.desc.equals("()V")) continue;
            for (org.objectweb.asm.tree.AbstractInsnNode node : method.instructions.toArray()) {
                if (!(node instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) node;
                if (call.owner.equals(cached.name) && call.name.equals("finishProcessing")
                        && call.desc.equals("(I)V")) commits++;
            }
        }
        assertEquals(1, commits);
    }

    @Test void hybridBindingsMatchThePinnedMachines() throws IOException {
        String[][] cases = {
                {"factory/TileEntitySawingFactory", "SawmillRecipe"},
                {"machine/TileEntityPrecisionSawmill", "SawmillRecipe"},
                {"factory/TileEntityCombiningFactory", "CombinerRecipe"},
                {"machine/TileEntityCombiner", "CombinerRecipe"},
                {"factory/TileEntityItemStackChemicalToItemStackFactory", "ItemStackChemicalToItemStackRecipe"},
                {"machine/TileEntityAntiprotonicNucleosynthesizer", "NucleosynthesizingRecipe"},
                {"machine/TileEntityMetallurgicInfuser", "ItemStackChemicalToItemStackRecipe"},
                {"machine/TileEntityPaintingMachine", "ItemStackChemicalToItemStackRecipe"},
                {"prefab/TileEntityAdvancedElectricMachine", "ItemStackChemicalToItemStackRecipe"}
        };
        for (String[] pair : cases) {
            ClassNode type = inspect("mekanism/common/tile/" + pair[0]);
            String desc = "(Lmekanism/api/recipes/" + pair[1] + ";I)Lmekanism/api/recipes/cache/CachedRecipe;";
            assertEquals(1L, type.methods.stream().filter(m -> m.name.equals("createNewCachedRecipe")
                    && m.desc.equals(desc)).count(), type.name);
            if (pair[1].equals("CombinerRecipe")) {
                String[] fields = pair[0].startsWith("factory/") ? new String[]{"extraSlot"}
                        : new String[]{"mainInputSlot", "extraInputSlot", "outputSlot"};
                for (String field : fields) assertTrue(type.fields.stream().anyMatch(f -> f.name.equals(field)), field);
                continue;
            }
            if (pair[0].startsWith("factory/")) continue;
            for (String slot : new String[]{"Input", "Output"}) {
                assertTrue(type.fields.stream().anyMatch(f -> f.name.equals(slot.toLowerCase(java.util.Locale.ROOT) + "Slot")
                        && f.desc.equals("Lmekanism/common/inventory/slot/" + slot + "InventorySlot;")), type.name);
            }
        }
    }

    @Test void boilerSensorsReadSharedTankFields() throws IOException {
        ClassNode boiler = inspect("mekanism/common/content/boiler/BoilerMultiblockData");
        for (String name : new String[]{"waterTank", "steamTank", "superheatingElements"})
            assertTrue(boiler.fields.stream().anyMatch(field -> field.name.equals(name)), name);
    }

    private static ClassNode inspect(String name) throws IOException {
        try (InputStream stream = HookCompatibilityTest.class.getResourceAsStream("/" + name + ".class")) {
            assertNotNull(stream, name);
            ClassNode result = new ClassNode();
            new ClassReader(stream).accept(result, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return result;
        }
    }

    @Test void laneAccessorsMatchPinnedMekanism() throws IOException {
        var factory = inspect("mekanism/common/tile/factory/TileEntityFactory");
        assertTrue(factory.fields.stream().anyMatch(f -> f.name.equals("activeStates") && f.desc.equals("[Z")));
        assertTrue(factory.fields.stream().anyMatch(f -> f.name.equals("processInfoSlots") &&
                f.desc.equals("[Lmekanism/common/tile/factory/TileEntityFactory$ProcessInfo;")));
    }

    @Test void factoryCacheHook() throws IOException {
        checkHook(inspect("mekanism/common/tile/factory/TileEntityItemStackToItemStackFactory"));
    }

    @Test void standaloneMachineCacheHook() throws IOException {
        ClassNode machine = inspect("mekanism/common/tile/prefab/TileEntityElectricMachine");
        assertTrue(machine.fields.stream().anyMatch(f -> f.name.equals("inputSlot")
                && f.desc.equals("Lmekanism/common/inventory/slot/InputInventorySlot;")));
        assertTrue(machine.fields.stream().anyMatch(f -> f.name.equals("outputSlot")
                && f.desc.equals("Lmekanism/common/inventory/slot/OutputInventorySlot;")));
        checkHook(machine);
    }

    private void checkHook(ClassNode factory) {
        var method = factory.methods.stream().filter(m -> m.name.equals("createNewCachedRecipe")
                && m.desc.equals("(Lmekanism/api/recipes/ItemStackToItemStackRecipe;I)Lmekanism/api/recipes/cache/CachedRecipe;"))
                .findFirst().orElseThrow();
        assertEquals(1, Arrays.stream(method.instructions.toArray())
                .filter(i -> i instanceof MethodInsnNode call && call.name.equals("itemToItem")
                        && call.owner.equals("mekanism/api/recipes/cache/OneInputCachedRecipe")
                        && call.desc.equals("(Lmekanism/api/recipes/ItemStackToItemStackRecipe;Ljava/util/function/BooleanSupplier;"
                                + "Lmekanism/api/recipes/inputs/IInputHandler;Lmekanism/api/recipes/outputs/IOutputHandler;)"
                                + "Lmekanism/api/recipes/cache/OneInputCachedRecipe;")).count());
    }

    @Test void inputConsumptionPrecedesOutputCommit() throws IOException {
        var cached = inspect("mekanism/api/recipes/cache/OneInputCachedRecipe");
        var method = cached.methods.stream().filter(m -> m.name.equals("finishProcessing") && m.desc.equals("(I)V"))
                .findFirst().orElseThrow();
        var calls = Arrays.stream(method.instructions.toArray()).filter(i -> i instanceof MethodInsnNode)
                .map(i -> (MethodInsnNode) i)
                .filter(i -> i.owner.equals("mekanism/api/recipes/inputs/IInputHandler")
                        || i.owner.equals("mekanism/api/recipes/outputs/IOutputHandler"))
                .map(i -> i.name).toList();
        assertEquals(java.util.List.of("use", "handleOutput"), calls);
    }
}
