package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.api.Processing;
import dev.nstut.questweft.api.ResourceEvents;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.tile.base.TileEntityMekanism;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** A cache belongs to a single lane. Only compare the slots around its final recipe call. */
public final class HybridOperation {
    public interface Listener {
        void questweft$attach(HybridOperation operation);
    }

    private final TileEntityMekanism machine;
    private final String task;
    private final ResourceLocation recipe;
    private final IInventorySlot input;
    private final IInventorySlot output;
    private final IInventorySlot secondary;
    private final String family;
    private mekanism.api.chemical.IChemicalTank<?, ?> assistant;
    private long stock;
    private String chemical;
    private int extra;
    private ItemStack original = ItemStack.EMPTY;
    private int previous, operations;

    public HybridOperation(TileEntityMekanism machine, boolean factory, Object recipe, IInventorySlot input, IInventorySlot output) {
        this(machine, factory, recipe, input, output, null);
    }

    public HybridOperation(TileEntityMekanism machine, boolean factory, Object recipe, IInventorySlot input,
                           IInventorySlot output, IInventorySlot secondary) {
        family = recipe instanceof mekanism.api.recipes.MetallurgicInfuserRecipe ? "infusion"
                : recipe instanceof mekanism.api.recipes.PaintingRecipe ? "pigment"
                : recipe instanceof mekanism.api.recipes.ItemStackGasToItemStackRecipe
                || recipe instanceof mekanism.api.recipes.NucleosynthesizingRecipe ? "gas" : "";
        this.secondary = secondary;
        this.machine = machine;
        this.task = factory ? FactoryOperation.TASK : FactoryOperation.MACHINE_TASK;
        this.recipe = identify(machine, recipe);
        this.input = input;
        this.output = output;
    }

    private static ResourceLocation identify(TileEntityMekanism machine, Object recipe) {
        return ((mekanism.api.recipes.MekanismRecipe) recipe).getId();
    }

    // Gas recipes can consume on intermediate ticks. Count only an observed debit in the
    // cached recipe call, separately from the finished item. Shared factory tanks are
    // sampled around this lane only. Decline attribution when the tank is ambiguous.
    public void beforeDebit() {
        assistant = null;
        if (family.isEmpty()) return;
        java.util.List<? extends mekanism.api.chemical.IChemicalTank<?, ?>> tanks = switch (family) {
            case "infusion" -> machine.getInfusionTanks(null);
            case "pigment" -> machine.getPigmentTanks(null);
            default -> machine.getGasTanks(null);
        };
        if (tanks.size() != 1 || tanks.get(0).isEmpty()) return;
        assistant = tanks.get(0);
        stock = assistant.getStored();
        chemical = ChemicalEvents.name(family, assistant.getType().getRegistryName());
    }

    public void afterDebit(Object lane) {
        var tank = assistant;
        assistant = null;
        if (tank != null && stock > tank.getStored())
            ChemicalEvents.emit(machine, false, FactoryOperation.token(machine, lane), chemical, stock - tank.getStored(), ItemStack.EMPTY);
    }

    public void before(int count) {
        beforeDebit();
        original = input.getStack().copy();
        previous = output.getCount();
        if (secondary != null) extra = secondary.getCount();
        operations = count;
    }

    public void after(Object lane) {
        Object first = FactoryOperation.token(machine, lane);
        afterDebit(lane);
        ItemStack consumed = original;
        original = ItemStack.EMPTY;
        int used = consumed.getCount() - input.getCount();
        int made = output.getCount() - previous;
        if (recipe == null || operations <= 0 || used <= 0 || made <= 0 ||
                used % operations != 0 || made % operations != 0) return;
        if (secondary != null) {
            int usedExtra = extra - secondary.getCount();
            if (usedExtra <= 0 || usedExtra % operations != 0) return;
        }
        ItemStack product = output.getStack().copy();
        consumed.setCount(used / operations);
        product.setCount(made / operations);
        for (int i = 0; i < operations; i++) {
            Object token = i == 0 ? first : new Object();
            Processing.record(machine, task, token, recipe, consumed, product);
            Processing.recordUnits(machine, task.equals(FactoryOperation.TASK)
                    ? "questweft_mekanism:factory_output" : "questweft_mekanism:machine_output", token, recipe, consumed, product);
            ResourceEvents.produced(machine, token, recipe, consumed, product);
        }
    }
}
