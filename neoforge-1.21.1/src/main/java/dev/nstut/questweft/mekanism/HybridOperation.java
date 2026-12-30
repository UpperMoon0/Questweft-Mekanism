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
    private int extra;
    private ItemStack original = ItemStack.EMPTY;
    private int previous, operations;

    public HybridOperation(TileEntityMekanism machine, boolean factory, Object recipe, IInventorySlot input, IInventorySlot output) {
        this(machine, factory, recipe, input, output, null);
    }

    public HybridOperation(TileEntityMekanism machine, boolean factory, Object recipe, IInventorySlot input,
                           IInventorySlot output, IInventorySlot secondary) {
        this.secondary = secondary;
        this.machine = machine;
        this.task = factory ? FactoryOperation.TASK : FactoryOperation.MACHINE_TASK;
        this.recipe = identify(machine, recipe);
        this.input = input;
        this.output = output;
    }

    private static ResourceLocation identify(TileEntityMekanism machine, Object recipe) {
        if (machine instanceof mekanism.common.recipe.lookup.IRecipeLookupHandler<?> lookup) {
            for (var entry : lookup.getRecipeType().getRecipes(machine.getLevel())) {
                if (entry.value() == recipe) return entry.id();
            }
        }
        return null;
    }

    public void before(int count) {
        original = input.getStack().copy();
        previous = output.getCount();
        if (secondary != null) extra = secondary.getCount();
        operations = count;
    }

    public void after(Object lane) {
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
            Object token = i == 0 ? FactoryOperation.token(machine, lane) : new Object();
            Processing.record(machine, task, token, recipe, consumed, product);
            ResourceEvents.produced(machine, token, recipe, consumed, product);
        }
    }
}
