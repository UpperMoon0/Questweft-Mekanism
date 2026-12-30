package dev.nstut.questweft.mekanism.launch;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

/** Meter only committed processing costs and generator additions, before any later export. */
final class EnergyTransformer {
    private static final String PREFIX = "dev/nstut/questweft/mekanism/";
    static final String HOOK = PREFIX + "EnergyCommit";
    static final String SCOPE = PREFIX + "EnergyScope";
    private static final String FIELD = "questweft$energyToken";
    private static final String OBJECT = "Ljava/lang/Object;";
    private static final String TILE = "Lnet/minecraft/tileentity/TileEntity;";

    static byte[] apply(String name, byte[] original) {
        boolean generator = false;
        boolean factory = false;
        String action = "onUpdate";
        switch (name) {
            case "mekanism.common.tile.TileEntityFactory": factory = true; break;
            case "mekanism.common.tile.prefab.TileEntityElectricMachine":
            case "mekanism.common.tile.prefab.TileEntityDoubleElectricMachine":
            case "mekanism.common.tile.prefab.TileEntityAdvancedElectricMachine":
            case "mekanism.common.tile.TileEntityChanceMachine":
            case "mekanism.common.tile.TileEntityChemicalOxidizer":
            case "mekanism.common.tile.TileEntityChemicalCrystallizer":
            case "mekanism.common.tile.TileEntityChemicalWasher":
            case "mekanism.common.tile.TileEntityChemicalDissolutionChamber":
            case "mekanism.common.tile.TileEntityMetallurgicInfuser":
            case "mekanism.common.tile.TileEntityDigitalMiner":
                break;
            case "mekanism.generators.common.tile.TileEntityHeatGenerator":
                action = "simulateHeat";
                generator = true;
                break;
            case "mekanism.generators.common.tile.TileEntitySolarGenerator":
            case "mekanism.generators.common.tile.TileEntityWindGenerator":
            case "mekanism.generators.common.tile.TileEntityGasGenerator":
            case "mekanism.generators.common.tile.TileEntityBioGenerator":
                generator = true;
                break;
            default: return original;
        }
        ClassNode type = new ClassNode();
        new ClassReader(original).accept(type, 0);
        if (type.interfaces.contains(SCOPE)) return original;
        int sites = 0;
        for (MethodNode method : type.methods) {
            if (!action.equals(method.name) || !(action.equals("onUpdate") ? "()V" : "()[D").equals(method.desc)) continue;
            int saved = method.maxLocals;
            method.maxLocals += 2;
            for (AbstractInsnNode node : method.instructions.toArray()) {
                if (node.getOpcode() == Opcodes.RETURN || node.getOpcode() == Opcodes.ARETURN)
                    method.instructions.insertBefore(node, scope(type.name, false));
                if (!write(node) || node.getPrevious().getOpcode() != (generator ? Opcodes.DADD : Opcodes.DSUB)) continue;
                InsnList before = new InsnList();
                before.add(new VarInsnNode(Opcodes.ALOAD, 0));
                before.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "stored", "(" + TILE + ")D", false));
                before.add(new VarInsnNode(Opcodes.DSTORE, saved));
                method.instructions.insertBefore(node.getPrevious(), before);
                InsnList after = new InsnList();
                after.add(new VarInsnNode(Opcodes.ALOAD, 0));
                after.add(new VarInsnNode(Opcodes.DLOAD, saved));
                after.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
                        generator ? "generated" : "consumed", "(" + TILE + "D)V", false));
                // Each factory branch debits after its lane's recipe and gas draw.
                if (factory) after.add(scope(type.name, true));
                method.instructions.insert(node, after);
                sites++;
            }
            method.instructions.insert(scope(type.name, true));
        }
        if (sites != (factory ? 2 : 1)) return original;
        type.interfaces.add(SCOPE);
        type.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_TRANSIENT, FIELD, OBJECT, null, null));
        MethodNode get = new MethodNode(Opcodes.ACC_PUBLIC, "questweft$token", "()" + OBJECT, null, null);
        get.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        get.instructions.add(new FieldInsnNode(Opcodes.GETFIELD, type.name, FIELD, OBJECT));
        get.instructions.add(new InsnNode(Opcodes.ARETURN));
        type.methods.add(get);
        MethodNode set = new MethodNode(Opcodes.ACC_PUBLIC, "questweft$token", "(" + OBJECT + ")V", null, null);
        set.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        set.instructions.add(new VarInsnNode(Opcodes.ALOAD, 1));
        set.instructions.add(new FieldInsnNode(Opcodes.PUTFIELD, type.name, FIELD, OBJECT));
        set.instructions.add(new InsnNode(Opcodes.RETURN));
        type.methods.add(set);
        ClassWriter result = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        type.accept(result);
        return result.toByteArray();
    }

    private static boolean write(AbstractInsnNode node) {
        if (node.getOpcode() == Opcodes.PUTFIELD) {
            FieldInsnNode field = (FieldInsnNode)node;
            return "electricityStored".equals(field.name) && "D".equals(field.desc);
        }
        if (node.getOpcode() != Opcodes.INVOKEVIRTUAL) return false;
        MethodInsnNode method = (MethodInsnNode)node;
        return "setEnergy".equals(method.name) && "(D)V".equals(method.desc);
    }

    private static InsnList scope(String owner, boolean active) {
        InsnList code = new InsnList();
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        if (active) code.add(new FieldInsnNode(Opcodes.GETSTATIC, SCOPE, "ACTIVE", OBJECT));
        else code.add(new InsnNode(Opcodes.ACONST_NULL));
        code.add(new FieldInsnNode(Opcodes.PUTFIELD, owner, FIELD, OBJECT));
        return code;
    }
}
