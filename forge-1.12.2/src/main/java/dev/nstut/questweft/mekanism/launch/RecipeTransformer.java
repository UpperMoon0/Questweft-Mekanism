package dev.nstut.questweft.mekanism.launch;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Only after FML remapping. Do not load machine or mod classes during transformation. */
public final class RecipeTransformer implements IClassTransformer {
    private static final String RECIPE = "mekanism/common/recipe/machines/BasicMachineRecipe";
    private static final String SLOTS = "Lnet/minecraft/util/NonNullList;II";
    static final String HOOK = "dev/nstut/questweft/mekanism/RecipeCommit";

    @Override public byte[] transform(String name, String mapped, byte[] bytes) {
        if (bytes == null || mapped == null) return bytes;
        return EnergyTransformer.apply(mapped, recipes(mapped, ChemicalTransformer.apply(mapped, bytes)));
    }

    private static byte[] recipes(String mapped, byte[] bytes) {
        final String machines = "mekanism/common/recipe/machines/";
        String advanced = machines + "AdvancedMachineRecipe";
        String infusion = machines + "MetallurgicInfuserRecipe";
        String combining = machines + "DoubleMachineRecipe";
        String sawing = machines + "ChanceMachineRecipe";
        String oxidizer = machines + "OxidationRecipe";
        String crystal = machines + "CrystallizerRecipe";
        String recipe;
        switch (mapped) {
            case "mekanism.common.tile.TileEntityDigitalMiner": return miner(bytes);
            case "mekanism.common.transmitters.TransporterImpl": return transporter(bytes);
            case "mekanism.common.tile.TileEntityFactory": recipe = null; break;
            case "mekanism.common.tile.prefab.TileEntityElectricMachine": recipe = RECIPE; break;
            case "mekanism.common.tile.prefab.TileEntityAdvancedElectricMachine": recipe = advanced; break;
            case "mekanism.common.tile.prefab.TileEntityDoubleElectricMachine": recipe = combining; break;
            case "mekanism.common.tile.TileEntityChanceMachine": recipe = sawing; break;
            case "mekanism.common.tile.TileEntityMetallurgicInfuser": recipe = infusion; break;
            case "mekanism.common.tile.TileEntityChemicalOxidizer": recipe = oxidizer; break;
            case "mekanism.common.tile.TileEntityChemicalCrystallizer": recipe = crystal; break;
            default: return bytes;
        }
        boolean factory = recipe == null;
        String items = "Lnet/minecraft/util/NonNullList;";
        String gas = "Lmekanism/api/gas/GasTank;";
        String expected = factory ? "(II)V" : "(L" + recipe + ";)V";
        ClassNode type = new ClassNode();
        new ClassReader(bytes).accept(type, 0);
        int changes = 0;
        for (MethodNode method : type.methods) {
            if (!"operate".equals(method.name) || !expected.equals(method.desc)) continue;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (insn.getOpcode() != Opcodes.INVOKEVIRTUAL) continue;
                MethodInsnNode call = (MethodInsnNode)insn;
                if (!factory && !recipe.equals(call.owner)) continue;
                String descriptor;
                if (RECIPE.equals(call.owner)) descriptor = SLOTS;
                else if (advanced.equals(call.owner)) descriptor = SLOTS + gas + "I";
                else if (infusion.equals(call.owner)) descriptor = SLOTS + "Lmekanism/common/InfuseStorage;";
                else if (combining.equals(call.owner) || sawing.equals(call.owner)) descriptor = SLOTS + "I";
                else if (!factory && oxidizer.equals(call.owner)) descriptor = items + gas;
                else if (!factory && crystal.equals(call.owner)) descriptor = gas + items;
                else continue;
                String entryPoint = infusion.equals(call.owner) ? "output" : "operate";
                if (!entryPoint.equals(call.name) || !("(" + descriptor + ")V").equals(call.desc)) continue;
                method.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, 0));
                method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "run",
                        "(L" + call.owner + ";" + descriptor + "Lnet/minecraft/tileentity/TileEntity;)V", false));
                changes++;
            }
        }
        // A changed upstream dispatch should leave processing unavailable and gameplay intact.
        if (changes != (factory ? 5 : 1)) return bytes;
        if (factory) addLaneReading(type);
        ClassWriter result = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        type.accept(result);
        return result.toByteArray();
    }

    private static byte[] miner(byte[] bytes) {
        ClassNode type = new ClassNode();
        new ClassReader(bytes).accept(type, 0);
        int changes = 0;
        String tile = "Lnet/minecraft/tileentity/TileEntity;";
        for (MethodNode method : type.methods)
            for (AbstractInsnNode insn : method.instructions.toArray())
                if (insn instanceof MethodInsnNode && HOOK.equals(((MethodInsnNode)insn).owner)) return bytes;
        for (MethodNode method : type.methods) {
            if (!"onUpdate".equals(method.name) || !"()V".equals(method.desc)) continue;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (insn.getOpcode() != Opcodes.INVOKEVIRTUAL) continue;
                MethodInsnNode call = (MethodInsnNode)insn;
                if (!type.name.equals(call.owner) || !"add".equals(call.name)
                        || !"(Ljava/util/List;)V".equals(call.desc)) continue;
                int local = method.maxLocals++;
                InsnList before = new InsnList();
                before.add(new VarInsnNode(Opcodes.ALOAD, 0));
                before.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "beforeMine", "(" + tile + ")[I", false));
                before.add(new VarInsnNode(Opcodes.ASTORE, local));
                method.instructions.insertBefore(call, before);
                InsnList after = new InsnList();
                after.add(new VarInsnNode(Opcodes.ALOAD, 0));
                after.add(new VarInsnNode(Opcodes.ALOAD, local));
                after.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "mine", "(" + tile + "[I)V", false));
                method.instructions.insert(call, after);
                changes++;
            }
        }
        if (changes != 1) return bytes;
        ClassWriter result = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        type.accept(result);
        return result.toByteArray();
    }

    private static byte[] transporter(byte[] bytes) {
        String hook = "dev/nstut/questweft/mekanism/TransportFlow";
        String request = "Lmekanism/common/content/transporter/TransitRequest";
        String args = "(Lnet/minecraft/tileentity/TileEntity;" + request + ";Lnet/minecraft/util/EnumFacing;Z";
        String result = ")" + request + "$TransitResponse;";
        ClassNode type = new ClassNode();
        new ClassReader(bytes).accept(type, 0);
        int changed = 0;
        for (MethodNode method : type.methods) {
            if (!"update".equals(method.name) || !"()V".equals(method.desc)) continue;
            for (AbstractInsnNode node : method.instructions.toArray()) {
                if (node.getOpcode() != Opcodes.INVOKESTATIC) continue;
                MethodInsnNode call = (MethodInsnNode) node;
                if (!"mekanism/common/util/InventoryUtils".equals(call.owner)
                        || !"putStackInInventory".equals(call.name) || !(args + result).equals(call.desc)) continue;
                method.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, 0));
                method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, hook, "insert",
                        args + "L" + type.name + ";" + result, false));
                changed++;
            }
        }
        if (changed != 1) return bytes;
        type.interfaces.add(hook + "$Installed");
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        type.accept(writer);
        return writer.toByteArray();
    }

    // 9.8 does not expose per-lane activity. Both the advance and completion branches
    // debit energy once per executing lane. An idle or blocked lane takes neither branch.
    private static void addLaneReading(ClassNode type) {
        final String field = "questweft$running";
        final String contract = "dev/nstut/questweft/mekanism/LaneReading";
        if (type.interfaces.contains(contract)) return;
        for (MethodNode update : type.methods) {
            if (!"onUpdate".equals(update.name) || !"()V".equals(update.desc)) continue;
            java.util.List<FieldInsnNode> charges = new java.util.ArrayList<>();
            for (AbstractInsnNode node : update.instructions.toArray()) {
                if (node.getOpcode() != Opcodes.PUTFIELD) continue;
                FieldInsnNode write = (FieldInsnNode)node;
                if (type.name.equals(write.owner) && "electricityStored".equals(write.name)
                        && "D".equals(write.desc) && node.getPrevious().getOpcode() == Opcodes.DSUB) charges.add(write);
            }
            if (charges.size() != 2) return;
            type.interfaces.add(contract);
            type.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_TRANSIENT, field, "I", null, null));
            MethodNode getter = new MethodNode(Opcodes.ACC_PUBLIC, "questweft$activeLanes", "()I", null, null);
            getter.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
            getter.instructions.add(new FieldInsnNode(Opcodes.GETFIELD, type.name, field, "I"));
            getter.instructions.add(new InsnNode(Opcodes.IRETURN));
            type.methods.add(getter);
            InsnList reset = new InsnList();
            reset.add(new VarInsnNode(Opcodes.ALOAD, 0));
            reset.add(new InsnNode(Opcodes.ICONST_0));
            reset.add(new FieldInsnNode(Opcodes.PUTFIELD, type.name, field, "I"));
            update.instructions.insert(reset);
            for (FieldInsnNode charge : charges) {
                InsnList increment = new InsnList();
                increment.add(new VarInsnNode(Opcodes.ALOAD, 0));
                increment.add(new InsnNode(Opcodes.DUP));
                increment.add(new FieldInsnNode(Opcodes.GETFIELD, type.name, field, "I"));
                increment.add(new InsnNode(Opcodes.ICONST_1));
                increment.add(new InsnNode(Opcodes.IADD));
                increment.add(new FieldInsnNode(Opcodes.PUTFIELD, type.name, field, "I"));
                update.instructions.insert(charge, increment);
            }
            return;
        }
    }
}
