package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.ProcessingTask;
import java.util.Map;
import java.util.WeakHashMap;
import mekanism.api.gas.Gas;
import mekanism.api.gas.GasStack;
import mekanism.api.gas.GasTank;
import mekanism.common.recipe.machines.DissolutionRecipe;
import mekanism.common.recipe.machines.WasherRecipe;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fluids.FluidTank;

/** The industrial update loop can debit the same gas twice on a completing lane. */
public final class ChemicalCommit {
    private static final ResourceLocation USED = new ResourceLocation(LegacyMetrics.ID, "chemical_consumption");
    private static final ResourceLocation MADE = new ResourceLocation(LegacyMetrics.ID, "chemical_production");
    static final ResourceLocation INFUSION = new ResourceLocation(LegacyMetrics.ID, "infusion_consumption");

    // Only paired sites in the current server update may share an operation.
    private static final Map<TileEntity, ChemicalCommit> steps = new WeakHashMap<>();
    private final Object token;
    private final Gas gas;
    private final int consumed;

    private ChemicalCommit(TileEntity tile, Gas gas, int consumed) {
        token = EnergyCommit.token(tile);
        this.gas = gas;
        this.consumed = consumed;
    }

    public static void reset(TileEntity tile) {
        if (tile.getWorld() != null && !tile.getWorld().isRemote) steps.remove(tile);
    }

    static Object advanced(TileEntity tile, Gas gas, int consumed) {
        ChemicalCommit step = new ChemicalCommit(tile, gas, consumed);
        if (tile.getWorld() != null && !tile.getWorld().isRemote) steps.put(tile, step);
        return step.token;
    }

    /** Both the advancing and completing branches end with this exact draw. */
    public static GasStack draw(GasTank tank, int amount, boolean execute, TileEntity tile) {
        GasStack taken = tank.draw(amount, execute);
        if (!execute || tile.getWorld() == null || tile.getWorld().isRemote) return taken;
        ChemicalCommit step = steps.remove(tile);
        Gas gas = taken == null ? null : taken.getGas();
        long used = taken == null ? 0 : taken.amount;
        if (step != null && step.consumed > 0 && (gas == null || gas == step.gas)) {
            used += step.consumed;
            gas = step.gas;
        }
        if (used > 0 && gas != null) consume(tile, step == null ? EnergyCommit.token(tile) : step.token, gas, used);
        return taken;
    }

    private static void consume(TileEntity tile, Object token, Gas gas, long amount) {
        ProcessingTask.quantity(tile, USED, token, null, ItemStack.EMPTY, ItemStack.EMPTY, gas.getName(), amount);
    }

    /** The dissolution chamber draws its reagent before committing the ore output. */
    public static GasStack reagent(GasTank tank, int amount, boolean execute, TileEntity tile) {
        GasStack taken = tank.draw(amount, execute);
        if (execute && taken != null && taken.amount > 0 && tile.getWorld() != null && !tile.getWorld().isRemote) {
            ChemicalCommit step = new ChemicalCommit(tile, taken.getGas(), taken.amount);
            steps.put(tile, step);
            consume(tile, step.token, taken.getGas(), taken.amount);
        }
        return taken;
    }

    public static void dissolve(DissolutionRecipe recipe, NonNullList<ItemStack> slots, GasTank output, TileEntity tile) {
        int before = output.getStored();
        ItemStack input = slots.get(1).copy();
        recipe.operate(slots, output);
        if (tile.getWorld() == null || tile.getWorld().isRemote) return;
        ChemicalCommit step = steps.remove(tile);
        int made = output.getStored() - before;
        if (input.getCount() <= slots.get(1).getCount() || made <= 0 || output.getGasType() == null) return;
        ProcessingTask.quantity(tile, MADE, step == null ? EnergyCommit.token(tile) : step.token, null,
                input, ItemStack.EMPTY, output.getGasType().getName(), made);
    }

    public static void wash(WasherRecipe recipe, GasTank input, FluidTank water, GasTank output, int count, TileEntity tile) {
        int stored = input.getStored(), before = output.getStored();
        Gas dirty = input.getGasType();
        recipe.operate(input, water, output, count);
        int used = stored - input.getStored(), made = output.getStored() - before;
        if (dirty == null || output.getGasType() == null || used <= 0 || made <= 0) return;
        Object token = EnergyCommit.token(tile);
        consume(tile, token, dirty, used);
        ProcessingTask.quantity(tile, MADE, token, null, ItemStack.EMPTY, ItemStack.EMPTY,
                output.getGasType().getName(), made);
    }
}
