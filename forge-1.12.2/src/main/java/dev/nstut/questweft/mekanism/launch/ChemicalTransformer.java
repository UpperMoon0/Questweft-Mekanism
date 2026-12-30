package dev.nstut.questweft.mekanism.launch;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

/** Match the pinned recipe and draw sites, never generic tank transfers. */
final class ChemicalTransformer {
    static final String HOOK = "dev/nstut/questweft/mekanism/ChemicalCommit";
    private static final String TANK = "mekanism/api/gas/GasTank";
    private static final String GAS = "L" + TANK + ";";
    private static final String TILE = "Lnet/minecraft/tileentity/TileEntity;";
    private static final String RECIPES = "mekanism/common/recipe/machines/";

    static byte[] apply(String name, byte[] original) {
        int draws, recipes;
        switch (name) {
            case "mekanism.common.tile.TileEntityFactory": draws = 2; recipes = 0; break;
            case "mekanism.common.tile.prefab.TileEntityAdvancedElectricMachine": draws = 1; recipes = 0; break;
            case "mekanism.common.tile.TileEntityChemicalDissolutionChamber": draws = 1; recipes = 1; break;
            case "mekanism.common.tile.TileEntityChemicalWasher": draws = 0; recipes = 1; break;
            default: return original;
        }
        ClassNode type = new ClassNode();
        new ClassReader(original).accept(type, 0);
        MethodNode update = null;
        for (MethodNode method : type.methods) {
            boolean tick = "onUpdate".equals(method.name) && "()V".equals(method.desc);
            if (tick) update = method;
            boolean reagent = "minorOperate".equals(method.name) && "()V".equals(method.desc);
            boolean output = "operate".equals(method.name);
            if (!tick && !reagent && !output) continue;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (insn.getOpcode() != Opcodes.INVOKEVIRTUAL) continue;
                MethodInsnNode call = (MethodInsnNode)insn;
                String hook;
                if ((tick || reagent) && TANK.equals(call.owner) && "draw".equals(call.name)
                        && "(IZ)Lmekanism/api/gas/GasStack;".equals(call.desc)) {
                    hook = reagent ? "reagent" : "draw";
                    draws--;
                } else if (output && "operate".equals(call.name) && (RECIPES + "WasherRecipe").equals(call.owner)
                        && ("(" + GAS + "Lnet/minecraftforge/fluids/FluidTank;" + GAS + "I)V").equals(call.desc)) {
                    hook = "wash";
                    recipes--;
                } else if (output && "operate".equals(call.name) && (RECIPES + "DissolutionRecipe").equals(call.owner)
                        && ("(Lnet/minecraft/util/NonNullList;" + GAS + ")V").equals(call.desc)) {
                    hook = "dissolve";
                    recipes--;
                } else continue;
                method.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, 0));
                String desc = "(L" + call.owner + ";" + call.desc.substring(1).replace(")", TILE + ")");
                method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, hook, desc, false));
            }
        }
        if (draws != 0 || recipes != 0 || update == null) return original;
        InsnList reset = new InsnList();
        reset.add(new VarInsnNode(Opcodes.ALOAD, 0));
        reset.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "reset", "(" + TILE + ")V", false));
        update.instructions.insert(reset);
        ClassWriter result = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        type.accept(result);
        return result.toByteArray();
    }
}
