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
    private static void uniqueCalls(String type, String method, String... required) throws IOException {
        java.util.List<String> found = new java.util.ArrayList<>();
        for (org.objectweb.asm.tree.MethodNode node : inspect("mekanism/common/" + type).methods) {
            if (!node.name.equals(method)) continue;
            for (org.objectweb.asm.tree.AbstractInsnNode i : node.instructions.toArray()) {
                if (!(i instanceof MethodInsnNode)) continue;
                String name = ((MethodInsnNode)i).name;
                if (Arrays.asList(required).contains(name)) found.add(name);
            }
        }
        assertEquals(Arrays.asList(required), found, type + "." + method);
    }

    @Test void acceptedItemsFollowTheUpstreamCommitPoints() throws IOException {
        uniqueCalls("tile/qio/TileEntityQIOImporter", "tryImport",
                "extractItem", "addItem", "getToUse", "extractItem", "areItemsStackable");
        uniqueCalls("tile/qio/TileEntityQIOExporter$EfficientEjector", "eject", "insertItem", "removeByType");
        uniqueCalls("content/network/transmitter/LogisticalTransporterBase", "tick", "addToInventory", "getRejected");
        uniqueCalls("tile/machine/TileEntityDigitalMiner", "tryMineBlock", "getDrops", "canInsert", "setReplace", "add");
        uniqueCalls("tile/machine/TileEntityDigitalMiner", "add", "insertItem");
    }

    @Test void pipeAndTubeRatesReadTheCompletedDistributionPass() throws IOException {
        for (String type : new String[]{"FluidNetwork", "BoxedChemicalNetwork"}) {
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

    @Test void assistedRecipeDebitBoundaries() throws IOException {
        ClassNode cached = inspect("mekanism/api/recipes/cache/CachedRecipe");
        for (String target : new String[]{"useResources", "finishProcessing"}) {
            int boundaries = 0;
            for (org.objectweb.asm.tree.MethodNode method : cached.methods) {
                if (!method.name.equals("process")) continue;
                for (org.objectweb.asm.tree.AbstractInsnNode insn : method.instructions.toArray()) {
                    if (!(insn instanceof MethodInsnNode)) continue;
                    MethodInsnNode call = (MethodInsnNode)insn;
                    if (call.owner.equals(cached.name) && target.equals(call.name) && "(I)V".equals(call.desc)) boundaries++;
                }
            }
            assertEquals(1, boundaries, target);
        }
    }

    @Test void chemicalProcessingHasExactlyOneTransactionBoundary() throws IOException {
        for (String machine : new String[]{"ChemicalCrystallizer", "ChemicalOxidizer"}) {
            ClassNode tile = inspect("mekanism/common/tile/machine/TileEntity" + machine);
            int transactions = 0;
            for (org.objectweb.asm.tree.MethodNode method : tile.methods) {
                if (!method.name.equals("onUpdateServer")) continue;
                for (org.objectweb.asm.tree.AbstractInsnNode node : method.instructions.toArray()) {
                    if (!(node instanceof MethodInsnNode)) continue;
                    MethodInsnNode call = (MethodInsnNode)node;
                    if (call.owner.equals("mekanism/common/recipe/lookup/monitor/RecipeCacheLookupMonitor")
                            && call.name.equals("updateAndProcess") && call.desc.equals("()Z")) transactions++;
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
                {"factory/TileEntityItemStackGasToItemStackFactory", "ItemStackGasToItemStackRecipe"},
                {"factory/TileEntityMetallurgicInfuserFactory", "MetallurgicInfuserRecipe"},
                {"machine/TileEntityAntiprotonicNucleosynthesizer", "NucleosynthesizingRecipe"},
                {"machine/TileEntityMetallurgicInfuser", "MetallurgicInfuserRecipe"},
                {"machine/TileEntityPaintingMachine", "PaintingRecipe"},
                {"prefab/TileEntityAdvancedElectricMachine", "ItemStackGasToItemStackRecipe"}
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
        ClassNode factory = inspect("mekanism/common/tile/factory/TileEntityFactory");
        assertTrue(factory.fields.stream().anyMatch(f -> f.name.equals("activeStates") && f.desc.equals("[Z")));
        assertTrue(factory.fields.stream().anyMatch(f -> f.name.equals("processInfoSlots") &&
                f.desc.equals("[Lmekanism/common/base/ProcessInfo;")));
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
        org.objectweb.asm.tree.MethodNode method = factory.methods.stream().filter(m -> m.name.equals("createNewCachedRecipe")
                && m.desc.equals("(Lmekanism/api/recipes/ItemStackToItemStackRecipe;I)Lmekanism/api/recipes/cache/CachedRecipe;"))
                .findFirst().orElseThrow(AssertionError::new);
        assertEquals(1, Arrays.stream(method.instructions.toArray())
                .filter(i -> i instanceof MethodInsnNode).map(i -> (MethodInsnNode)i)
                .filter(call -> call.name.equals("<init>")
                        && call.owner.equals("mekanism/api/recipes/cache/ItemStackToItemStackCachedRecipe")
                        && call.desc.equals("(Lmekanism/api/recipes/ItemStackToItemStackRecipe;"
                                + "Lmekanism/api/recipes/inputs/IInputHandler;Lmekanism/api/recipes/outputs/IOutputHandler;)"
                                + "V")).count());
    }

    @Test void inputConsumptionPrecedesOutputCommit() throws IOException {
        ClassNode cached = inspect("mekanism/api/recipes/cache/ItemStackToItemStackCachedRecipe");
        org.objectweb.asm.tree.MethodNode method = cached.methods.stream().filter(m -> m.name.equals("finishProcessing") && m.desc.equals("(I)V"))
                .findFirst().orElseThrow(AssertionError::new);
        java.util.List<String> calls = Arrays.stream(method.instructions.toArray()).filter(i -> i instanceof MethodInsnNode)
                .map(i -> (MethodInsnNode) i)
                .filter(i -> i.owner.equals("mekanism/api/recipes/inputs/IInputHandler")
                        || i.owner.equals("mekanism/api/recipes/outputs/IOutputHandler"))
                .map(i -> i.name).collect(java.util.stream.Collectors.toList());
        assertEquals(Arrays.asList("use", "handleOutput"), calls);
    }
}
