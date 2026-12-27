package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.api.Processing;
import mekanism.common.recipe.machines.BasicMachineRecipe;
import mekanism.common.tile.TileEntityFactory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.NonNullList;
import net.minecraftforge.items.ItemHandlerHelper;

/** The 9.8 recipe has no registry ID. Report exact stacks and leave recipe ID absent. */
public final class RecipeCommit {
    static final String FACTORY = LegacyMetrics.ID + ":factory_processing";
    static final String MACHINE = LegacyMetrics.ID + ":machine_processing";

    public static void run(BasicMachineRecipe<?> recipe, NonNullList<ItemStack> slots,
                           int input, int output, TileEntity machine) {
        ItemStack before = slots.get(input).copy();
        int existing = slots.get(output).getCount();
        recipe.operate(slots, input, output);
        ItemStack produced = recipe.getOutput().output;
        int used = recipe.getInput().ingredient.getCount();
        ItemStack actual = slots.get(output);
        if (before.isEmpty() || !Quantities.committed(before.getCount() - slots.get(input).getCount(), used,
                actual.getCount() - existing, produced.getCount())
                || !ItemHandlerHelper.canItemStacksStack(produced, actual)) return;
        before.setCount(used);
        String task = machine instanceof TileEntityFactory ? FACTORY : MACHINE;
        Processing.record(machine, task, new Object(), null, before, produced.copy());
    }
}
