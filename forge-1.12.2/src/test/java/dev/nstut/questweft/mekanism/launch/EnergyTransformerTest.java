package dev.nstut.questweft.mekanism.launch;

import java.io.InputStream;
import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;
import static org.junit.Assert.*;

public class EnergyTransformerTest {
    @Test public void matchOnlyKnownArithmeticSites() throws Exception {
        for (String tile : new String[]{"Factory", "DigitalMiner", "ChemicalDissolutionChamber", "ChemicalWasher",
                "ChemicalOxidizer", "ChemicalCrystallizer", "MetallurgicInfuser", "ChanceMachine"})
            check("mekanism.common.tile.TileEntity" + tile, "consumed", tile.equals("Factory") ? 2 : 1);
        for (String tile : new String[]{"", "Advanced", "Double"})
            check("mekanism.common.tile.prefab.TileEntity" + tile + "ElectricMachine", "consumed", 1);
        for (String tile : new String[]{"Solar", "Bio", "Wind", "Gas", "Heat"})
            check("mekanism.generators.common.tile.TileEntity" + tile + "Generator", "generated", 1);
    }

    private static void check(String target, String event, int count) throws Exception {
        byte[] original;
        try (InputStream in = EnergyTransformerTest.class.getResourceAsStream("/" + target.replace('.', '/') + ".class")) {
            assertNotNull(target, in);
            original = com.google.common.io.ByteStreams.toByteArray(in);
        }
        RecipeTransformer transformer = new RecipeTransformer();
        byte[] changed = transformer.transform(target, target, original);
        assertSame(changed, transformer.transform(target, target, changed));
        ClassNode type = new ClassNode();
        new ClassReader(changed).accept(type, 0);
        assertTrue(target, type.interfaces.contains(EnergyTransformer.SCOPE));
        int observed = 0, reported = 0;
        for (MethodNode m : type.methods) for (AbstractInsnNode n : m.instructions.toArray()) {
            if (!(n instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode)n;
            if (!EnergyTransformer.HOOK.equals(call.owner)) continue;
            assertEquals(target.endsWith("HeatGenerator") ? "simulateHeat" : "onUpdate", m.name);
            if ("stored".equals(call.name)) observed++;
            else {
                assertEquals(event, call.name);
                reported++;
            }
        }
        assertEquals(target, count, observed);
        assertEquals(target, count, reported);
    }
}
