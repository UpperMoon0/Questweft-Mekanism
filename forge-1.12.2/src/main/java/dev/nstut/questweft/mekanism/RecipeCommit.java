package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.api.Processing;
import dev.nstut.questweft.api.ResourceEvents;
import dev.nstut.questweft.ProcessingTask;
import mekanism.api.gas.GasTank;
import mekanism.common.InfuseStorage;
import mekanism.common.recipe.machines.ChanceMachineRecipe;
import mekanism.common.recipe.machines.DoubleMachineRecipe;
import mekanism.common.recipe.machines.AdvancedMachineRecipe;
import mekanism.common.recipe.machines.MetallurgicInfuserRecipe;
import mekanism.common.recipe.machines.CrystallizerRecipe;
import mekanism.common.recipe.machines.OxidationRecipe;
import net.minecraft.util.ResourceLocation;
import mekanism.common.recipe.machines.BasicMachineRecipe;
import mekanism.common.tile.TileEntityFactory;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.NonNullList;
import net.minecraftforge.items.ItemHandlerHelper;

/** The 9.8 recipe has no registry ID. Report exact stacks and leave recipe ID absent. */
public final class RecipeCommit {
    static final String FACTORY = LegacyMetrics.ID + ":factory_processing";
    static final String MACHINE = LegacyMetrics.ID + ":machine_processing";

    // Mekanism 9.8 calls add only after canInsert and setReplace succeed.
    // Its 27 output slots may merge drops into existing stacks before auto-eject.
    public static int[] beforeMine(TileEntity tile) {
        IInventory miner = (IInventory)tile;
        int[] before = new int[27];
        for (int i = 0; i < before.length; i++) before[i] = miner.getStackInSlot(i).getCount();
        return before;
    }

    public static void mine(TileEntity tile, int[] before) {
        IInventory miner = (IInventory)tile;
        ItemStack[] accepted = new ItemStack[before.length];
        for (int i = 0; i < before.length; i++) {
            ItemStack result = miner.getStackInSlot(i);
            int gain = result.getCount() - before[i];
            if (gain <= 0) continue;
            accepted[i] = result.copy();
            accepted[i].setCount(gain);
        }
        ProcessingTask.minedBatch(tile, EnergyCommit.token(tile), accepted);
    }

    public static void run(BasicMachineRecipe<?> recipe, NonNullList<ItemStack> slots,
                           int input, int output, TileEntity machine) {
        ItemStack before = slots.get(input).copy();
        int existing = slots.get(output).getCount();
        recipe.operate(slots, input, output);
        report(machine, slots, input, output, before, existing, recipe.getInput().ingredient.getCount(), recipe.getOutput().output);
    }

    public static void run(AdvancedMachineRecipe<?> recipe, NonNullList<ItemStack> slots,
                           int input, int output, GasTank gas, int needed, TileEntity machine) {
        ItemStack before = slots.get(input).copy();
        int existing = slots.get(output).getCount();
        int stored = gas.getStored();
        mekanism.api.gas.Gas kind = gas.getGasType();
        recipe.operate(slots, input, output, gas, needed);
        Object token = ChemicalCommit.advanced(machine, kind, stored - gas.getStored());
        report(machine, slots, input, output, before, existing, recipe.getInput().itemStack.getCount(),
                recipe.getOutput().output, ItemStack.EMPTY, token);
    }

    public static void run(MetallurgicInfuserRecipe recipe, NonNullList<ItemStack> slots,
                           int input, int output, InfuseStorage tank, TileEntity machine) {
        ItemStack before = slots.get(input).copy();
        int existing = slots.get(output).getCount();
        int stored = tank.getAmount();
        mekanism.api.infuse.InfuseType kind = tank.getType();
        recipe.output(slots, input, output, tank);
        Object token = EnergyCommit.token(machine);
        report(machine, slots, input, output, before, existing, recipe.getInput().inputStack.getCount(),
                recipe.getOutput().output, ItemStack.EMPTY, token);
        if (kind != null && stored > tank.getAmount())
            ProcessingTask.quantity(machine, ChemicalCommit.INFUSION, token, null, ItemStack.EMPTY, ItemStack.EMPTY,
                    kind.name, stored - tank.getAmount());
    }

    public static void run(DoubleMachineRecipe<?> recipe, NonNullList<ItemStack> slots,
                           int input, int extra, int output, TileEntity machine) {
        ItemStack before = slots.get(input).copy();
        int existing = slots.get(output).getCount();
        int second = slots.get(extra).getCount();
        recipe.operate(slots, input, extra, output);
        if (second - slots.get(extra).getCount() == recipe.getInput().extraStack.getCount()) {
            report(machine, slots, input, output, before, existing, recipe.getInput().itemStack.getCount(), recipe.getOutput().output);
        }
    }

    public static void run(ChanceMachineRecipe<?> recipe, NonNullList<ItemStack> slots,
                           int input, int output, int byproduct, TileEntity machine) {
        ItemStack before = slots.get(input).copy();
        int existing = slots.get(output).getCount();
        int secondary = slots.get(byproduct).getCount();
        recipe.operate(slots, input, output, byproduct);
        // Never roll checkSecondary again. Only the committed byproduct slot proves a successful draw.
        ItemStack actual = slots.get(byproduct);
        ItemStack expected = recipe.getOutput().secondaryOutput;
        boolean added = expected != null && !expected.isEmpty()
                && Quantities.secondary(secondary, actual.getCount(), expected.getCount())
                && ItemHandlerHelper.canItemStacksStack(expected, actual);
        report(machine, slots, input, output, before, existing, recipe.getInput().ingredient.getCount(),
                recipe.getOutput().primaryOutput, added ? expected : ItemStack.EMPTY);
    }

    private static void report(TileEntity machine, NonNullList<ItemStack> slots, int input, int output,
                               ItemStack before, int existing, int used, ItemStack produced) {
        report(machine, slots, input, output, before, existing, used, produced, ItemStack.EMPTY);
    }

    private static void report(TileEntity machine, NonNullList<ItemStack> slots, int input, int output,
                               ItemStack before, int existing, int used, ItemStack produced, ItemStack byproduct) {
        report(machine, slots, input, output, before, existing, used, produced, byproduct, EnergyCommit.token(machine));
    }

    private static void report(TileEntity machine, NonNullList<ItemStack> slots, int input, int output,
                               ItemStack before, int existing, int used, ItemStack produced, ItemStack byproduct,
                               Object operation) {
        ItemStack actual = slots.get(output);
        if (before.isEmpty() || !Quantities.committed(before.getCount() - slots.get(input).getCount(), used,
                actual.getCount() - existing, produced.getCount())
                || !ItemHandlerHelper.canItemStacksStack(produced, actual)) return;
        before.setCount(used);
        String task = machine instanceof TileEntityFactory ? FACTORY : MACHINE;
        Processing.record(machine, task, operation, null, before, produced.copy());
        // Both slots belong to one commit. A separate token could fund a freshly unlocked quest.
        if (byproduct.isEmpty()) ResourceEvents.produced(machine, operation, null, before, produced.copy());
        else ResourceEvents.producedBatch(machine, operation, null, before, produced.copy(), byproduct.copy());
    }

    public static void run(OxidationRecipe recipe, NonNullList<ItemStack> slots, GasTank tank, TileEntity machine) {
        ItemStack input = slots.get(0).copy();
        int before = tank.getStored();
        recipe.operate(slots, tank);
        int made = tank.getStored() - before;
        if (made <= 0 || input.getCount() <= slots.get(0).getCount() || tank.getGasType() == null) return;
        ProcessingTask.quantity(machine, new ResourceLocation(LegacyMetrics.ID, "chemical_production"),
                EnergyCommit.token(machine), null, input, ItemStack.EMPTY, tank.getGasType().getName(), made);
    }

    public static void run(CrystallizerRecipe recipe, GasTank tank, NonNullList<ItemStack> slots, TileEntity machine) {
        String gas = tank.getGasType() == null ? null : tank.getGasType().getName();
        int before = tank.getStored();
        int output = slots.get(1).getCount();
        recipe.operate(tank, slots);
        int used = before - tank.getStored();
        int made = slots.get(1).getCount() - output;
        if (gas == null || used <= 0 || made <= 0) return;
        ItemStack product = slots.get(1).copy();
        product.setCount(made);
        Object token = EnergyCommit.token(machine);
        ProcessingTask.quantity(machine, new ResourceLocation(LegacyMetrics.ID, "chemical_consumption"),
                token, null, ItemStack.EMPTY, ItemStack.EMPTY, gas, used);
        ResourceEvents.produced(machine, token, null, ItemStack.EMPTY, product);
    }
}
