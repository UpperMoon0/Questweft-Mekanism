package dev.nstut.questweft.mekanism.launch;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;
import static org.junit.Assert.*;

public class ChemicalTransformerTest {
    @Test public void actionSitesOnlyOnPinnedMachines() throws Exception {
        check("TileEntityFactory", "draw draw reset");
        check("prefab.TileEntityAdvancedElectricMachine", "draw reset");
        check("TileEntityChemicalDissolutionChamber", "dissolve reagent reset");
        check("TileEntityChemicalWasher", "reset wash");
    }

    private static void check(String tile, String expected) throws Exception {
        String target = "mekanism.common.tile." + tile;
        byte[] original;
        try (InputStream in = ChemicalTransformerTest.class.getResourceAsStream("/" + target.replace('.', '/') + ".class")) {
            assertNotNull(in);
            original = com.google.common.io.ByteStreams.toByteArray(in);
        }
        RecipeTransformer transformer = new RecipeTransformer();
        byte[] transformed = transformer.transform(target, target, original);
        assertSame(transformed, transformer.transform(target, target, transformed));
        ClassNode type = new ClassNode();
        new ClassReader(transformed).accept(type, 0);
        List<String> calls = new ArrayList<>();
        for (MethodNode method : type.methods) for (AbstractInsnNode i : method.instructions.toArray()) {
            if (!(i instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode)i;
            if (!ChemicalTransformer.HOOK.equals(call.owner)) continue;
            assertNotEquals("drawGas", method.name);
            calls.add(call.name);
        }
        Collections.sort(calls);
        assertEquals(expected, String.join(" ", calls));
    }
}
