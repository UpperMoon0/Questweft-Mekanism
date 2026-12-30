package dev.nstut.questweft.mekanism;

import org.junit.Test;
import static org.junit.Assert.*;

public class QuantitiesTest {
    @Test public void byproductRequiresNewlyInsertedFullStack() {
        assertFalse(Quantities.secondary(5, 5, 1));
        assertFalse(Quantities.secondary(5, 6, 2));
        assertFalse(Quantities.secondary(5, 8, 2));
        assertFalse(Quantities.secondary(5, 5, 0));
        assertTrue(Quantities.secondary(5, 7, 2));
    }

    @Test public void usesConfiguredForgeRatioBeyondIntegerRange() {
        assertEquals(1_000_000_000L, Quantities.forgeCapacity(2_500_000_000D, 0.4, false));
        assertEquals(4_000_000_000L, Quantities.forgeCapacity(8_000_000_001D, 0.5, false));
        assertEquals(-1, Quantities.forgeCapacity(250, 0.4, true));
        assertEquals(-1, Quantities.forgeCapacity(250, Double.NaN, false));
        assertEquals(-1, Quantities.forgeCapacity(Double.MAX_VALUE, 2, false));
    }

    private org.objectweb.asm.ClassReader bytecode(String name) throws java.io.IOException {
        try (java.io.InputStream input = getClass().getResourceAsStream("/" + name + ".class")) {
            assertNotNull(input);
            return new org.objectweb.asm.ClassReader(input);
        }
    }

    @Test public void legacyGeneratorSignalsMatchPinnedRelease() throws Exception {
        org.objectweb.asm.tree.ClassNode reactor = new org.objectweb.asm.tree.ClassNode();
        bytecode("mekanism/generators/common/FusionReactor").accept(reactor, 0);
        for (String name : new String[]{"isFormed", "isBurning"}) {
            assertTrue(reactor.methods.stream().anyMatch(m -> m.name.equals(name) && m.desc.equals("()Z")));
        }
        for (String name : new String[]{"getPlasmaTemp", "getCaseTemp"}) {
            assertTrue(reactor.methods.stream().anyMatch(m -> m.name.equals(name) && m.desc.equals("()D")));
        }
        org.objectweb.asm.tree.ClassNode turbine = new org.objectweb.asm.tree.ClassNode();
        bytecode("mekanism/generators/common/content/turbine/SynchronizedTurbineData").accept(turbine, 0);
        assertTrue(turbine.fields.stream().anyMatch(f -> f.name.equals("clientFlow") && f.desc.equals("I")));
        assertEquals("mekanism/generators/common/tile/turbine/TileEntityTurbineCasing",
                bytecode("mekanism/generators/common/tile/turbine/TileEntityTurbineValve").getSuperName());
    }

    @Test public void committedLegacyNetworkAndFrequencyFieldsMatchRelease() throws Exception {
        for (String type : new String[]{"FluidNetwork", "GasNetwork"}) {
            org.objectweb.asm.tree.ClassNode net = new org.objectweb.asm.tree.ClassNode();
            bytecode("mekanism/common/transmitters/grid/" + type).accept(net, 0);
            assertTrue(net.fields.stream().anyMatch(f -> f.name.equals("prevTransferAmount") && f.desc.equals("I")));
            assertTrue(net.methods.stream().anyMatch(m -> m.name.equals("tickEmit")));
        }
        org.objectweb.asm.tree.ClassNode endpoint = new org.objectweb.asm.tree.ClassNode();
        bytecode("mekanism/common/tile/TileEntityQuantumEntangloporter").accept(endpoint, 0);
        assertTrue(endpoint.fields.stream().anyMatch(f -> f.name.equals("frequency") &&
                f.desc.equals("Lmekanism/common/content/entangloporter/InventoryFrequency;")));
        assertTrue(endpoint.methods.stream().anyMatch(m -> m.name.equals("getEnergy") && m.desc.equals("()D")));
    }

    @Test public void sharedBuffersAreNeverLocalStock() throws Exception {
        // Forge strips optional interfaces during launch. Inspect real bytes without loading
        // those unrelated APIs (Redstone Flux and IC2) in the unit test JVM.
        String root = "mekanism/common/tile/";
        for (String name : new String[]{"transmitter/TileEntityUniversalCable", "transmitter/TileEntityPressurizedTube"}) {
            org.objectweb.asm.ClassReader tile = bytecode(root + name);
            assertEquals(root + "transmitter/TileEntityTransmitter", tile.getSuperName());
        }
        org.objectweb.asm.tree.ClassNode node = new org.objectweb.asm.tree.ClassNode();
        bytecode("dev/nstut/questweft/mekanism/LegacyMetrics").accept(node, 0);
        java.util.Set<String> guards = new java.util.HashSet<>();
        java.util.Set<String> calls = new java.util.HashSet<>();
        for (org.objectweb.asm.tree.MethodNode method : node.methods) {
            for (org.objectweb.asm.tree.AbstractInsnNode insn : method.instructions.toArray()) {
                if ("localStock".equals(method.name) && insn instanceof org.objectweb.asm.tree.LdcInsnNode) {
                    Object value = ((org.objectweb.asm.tree.LdcInsnNode)insn).cst;
                    if (value instanceof org.objectweb.asm.Type) guards.add(((org.objectweb.asm.Type)value).getInternalName());
                }
                if (insn instanceof org.objectweb.asm.tree.MethodInsnNode
                        && "localStock".equals(((org.objectweb.asm.tree.MethodInsnNode)insn).name)) calls.add(method.name);
            }
        }
        assertTrue(guards.contains(root + "TileEntityQuantumEntangloporter"));
        assertTrue(guards.contains(root + "transmitter/TileEntityTransmitter"));
        assertTrue(calls.contains("gas"));
        assertEquals(2, calls.size());
    }

    @Test public void requiresBothConsumptionAndOutput() {
        assertTrue(Quantities.committed(2, 2, 3, 3));
        assertFalse(Quantities.committed(0, 2, 3, 3));
        assertFalse(Quantities.committed(2, 2, 0, 3));
        assertFalse(Quantities.committed(0, 0, 0, 0));
    }

    @Test public void reportsOnlyRepresentableWholeJoules() {
        assertEquals(12, Quantities.whole(12.75));
        assertEquals(0, Quantities.whole(0));
        assertEquals(-1, Quantities.whole(-0.02));
        assertEquals(-1, Quantities.whole(Double.NaN));
        assertEquals(-1, Quantities.whole(Double.POSITIVE_INFINITY));
        assertEquals(-1, Quantities.whole(0x1p63));
    }

    @Test public void laneCountIgnoresResetCounters() {
        assertEquals(2, Quantities.partial(new int[]{0, 18, 0, 4, 0}));
        assertEquals(0, Quantities.partial(new int[]{0, 0, 0}));
    }
}
