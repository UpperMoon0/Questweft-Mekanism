package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.api.Processing;
import dev.nstut.questweft.api.ResourceEvents;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.recipes.ItemStackGasToItemStackRecipe;
import mekanism.api.recipes.MetallurgicInfuserRecipe;
import mekanism.api.recipes.PaintingRecipe;
import java.util.List;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.tile.base.TileEntityMekanism;
import net.minecraft.util.ResourceLocation;
import net.minecraft.item.ItemStack;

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
    private final IChemicalTank<?, ?> tank;
    private final String registry;
    private long stock;
    private ResourceLocation chemical;
    private int extra;
    private ItemStack original = ItemStack.EMPTY;
    private int previous, operations;

    public HybridOperation(TileEntityMekanism machine, boolean factory, Object recipe, IInventorySlot input, IInventorySlot output) {
        this(machine, factory, recipe, input, output, null);
    }

    public HybridOperation(TileEntityMekanism machine, boolean factory, Object recipe, IInventorySlot input,
                           IInventorySlot output, IInventorySlot secondary) {
        List<? extends IChemicalTank<?, ?>> tanks;
        if (recipe instanceof ItemStackGasToItemStackRecipe) {
            tanks = machine.getGasTanks(null);
            registry = "gas";
        } else if (recipe instanceof MetallurgicInfuserRecipe) {
            tanks = machine.getInfusionTanks(null);
            registry = "infusion";
        } else if (recipe instanceof PaintingRecipe) {
            tanks = machine.getPigmentTanks(null);
            registry = "pigment";
        } else {
            tanks = java.util.Collections.emptyList();
            registry = "";
        }
        tank = tanks.size() == 1 ? tanks.get(0) : null;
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

    // Each factory lane has its own cache. Observe just this call, even for shared tanks.
    public void beforeDebit() {
        chemical = null;
        if (tank != null && !tank.isEmpty() && tank.getStored() <= tank.getCapacity()) {
            stock = tank.getStored();
            chemical = tank.getType().getRegistryName();
        }
    }

    public void afterDebit(Object token) {
        ResourceLocation id = chemical;
        chemical = null;
        if (id == null || !tank.isEmpty() && !id.equals(tank.getType().getRegistryName())) return;
        long consumed = stock - tank.getStored();
        if (consumed > 0) ChemicalEvents.emit(machine, false, token == null ? new Object() : token,
                ChemicalEvents.label(id, registry), consumed, ItemStack.EMPTY);
    }

    public void before(int count) {
        beforeDebit();
        original = input.getStack().copy();
        previous = output.getCount();
        if (secondary != null) extra = secondary.getCount();
        operations = count;
    }

    public void after() {
        // A final debit and the item commit share the same pre-unlock eligibility.
        Object completion = new Object();
        afterDebit(completion);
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
            Object token = i == 0 ? completion : new Object();
            Processing.record(machine, task, token, recipe, consumed, product);
            ResourceEvents.produced(machine, token, recipe, consumed, product);
        }
    }
}
