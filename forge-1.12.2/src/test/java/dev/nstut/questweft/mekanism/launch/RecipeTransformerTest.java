package dev.nstut.questweft.mekanism.launch;

import java.io.InputStream;
import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;
import static org.junit.Assert.*;

public class RecipeTransformerTest {
    @Test public void redirectsOnlyOneCommitOnEachRealTile() throws Exception {
        RecipeTransformer transformer = new RecipeTransformer();
        for (String target : new String[]{"mekanism.common.tile.TileEntityFactory", "mekanism.common.tile.TileEntityDigitalMiner",
                "mekanism.common.tile.TileEntityChemicalOxidizer", "mekanism.common.tile.TileEntityChemicalCrystallizer",
                "mekanism.common.tile.prefab.TileEntityAdvancedElectricMachine",
                "mekanism.common.tile.prefab.TileEntityDoubleElectricMachine",
                "mekanism.common.tile.TileEntityChanceMachine",
                "mekanism.common.tile.TileEntityMetallurgicInfuser", "mekanism.common.tile.prefab.TileEntityElectricMachine"}) {
            byte[] original;
            try (InputStream stream = getClass().getResourceAsStream("/" + target.replace('.', '/') + ".class")) {
                assertNotNull(stream);
                original = com.google.common.io.ByteStreams.toByteArray(stream);
            }
            assertSame(original, transformer.transform(target, "unrelated.Class", original));
            byte[] transformed = transformer.transform(target, target, original);
            assertNotSame(original, transformed);
            assertSame(transformed, transformer.transform(target, target, transformed));
            ClassNode type = new ClassNode();
            new ClassReader(transformed).accept(type, 0);
            boolean factory = target.endsWith("Factory");
            assertEquals(factory, type.interfaces.contains("dev/nstut/questweft/mekanism/LaneReading"));
            int laneWrites = 0;
            int hooks = 0;
            for (MethodNode method : type.methods) {
                for (AbstractInsnNode node : method.instructions.toArray()) {
                    if (node.getOpcode() == org.objectweb.asm.Opcodes.PUTFIELD
                            && ((FieldInsnNode)node).name.equals("questweft$running")) {
                        assertEquals("onUpdate", method.name);
                        laneWrites++;
                    }
                    if (!(node instanceof MethodInsnNode)) continue;
                    MethodInsnNode call = (MethodInsnNode)node;
                    if (!RecipeTransformer.HOOK.equals(call.owner)) continue;
                    hooks++;
                    if (target.endsWith("DigitalMiner")) {
                        assertEquals("onUpdate", method.name);
                        assertEquals(hooks == 1 ? "beforeMine" : "mine", call.name);
                        assertEquals(org.objectweb.asm.Opcodes.INVOKESTATIC, call.getOpcode());
                        assertEquals("(Lnet/minecraft/tileentity/TileEntity;" + (hooks == 1 ? ")[I" : "[I)V"), call.desc);
                        continue;
                    }
                    assertEquals("operate", method.name);
                    assertEquals("run", call.name);
                    assertEquals(org.objectweb.asm.Opcodes.INVOKESTATIC, call.getOpcode());
                    if (target.contains("Chemical")) {
                        assertTrue(call.desc.contains("Lmekanism/api/gas/GasTank;"));
                        assertTrue(call.desc.endsWith("Lnet/minecraft/tileentity/TileEntity;)V"));
                    } else if (call.desc.contains("DoubleMachineRecipe;") || call.desc.contains("ChanceMachineRecipe;")) {
                        assertTrue(call.desc.contains(";IIILnet/minecraft/tileentity/TileEntity;"));
                    } else if (call.desc.contains("AdvancedMachineRecipe;")) {
                        assertTrue(call.desc.contains(";IILmekanism/api/gas/GasTank;I"));
                    } else if (call.desc.contains("MetallurgicInfuserRecipe;")) {
                        assertTrue(call.desc.contains(";IILmekanism/common/InfuseStorage;"));
                    } else assertEquals("(Lmekanism/common/recipe/machines/BasicMachineRecipe;Lnet/minecraft/util/NonNullList;IILnet/minecraft/tileentity/TileEntity;)V", call.desc);
                }
            }
            assertEquals(factory ? 5 : target.endsWith("DigitalMiner") ? 2 : 1, hooks);
            assertEquals(factory ? 3 : 0, laneWrites);
        }
    }
}
