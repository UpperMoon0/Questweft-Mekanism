package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.api.Processing;
import mekanism.api.recipes.ItemStackToItemStackRecipe;
import mekanism.api.recipes.inputs.InputIngredient;
import mekanism.api.recipes.inputs.IInputHandler;
import mekanism.api.recipes.outputs.IOutputHandler;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.tile.prefab.TileEntityElectricMachine;
import mekanism.common.tile.base.TileEntityMekanism;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.item.ItemStack;

/** Decorates one lane. Only the actual use/output pair in finishProcessing can publish an event. */
public final class FactoryOperation implements IInputHandler<ItemStack> {
    static final String TASK = LegacyMetrics.ID + ":factory_processing";
    static final String MACHINE_TASK = LegacyMetrics.ID + ":machine_processing";
    private final TileEntityMekanism machine;
    private final IInventorySlot inputSlot;
    private final IInventorySlot outputSlot;
    private final ItemStackToItemStackRecipe recipe;
    private final IInputHandler<ItemStack> input;
    private final IOutputHandler<ItemStack> output;
    private ItemStack consumed = ItemStack.EMPTY;
    private int operations;

    public FactoryOperation(TileEntityMekanism machine, IInventorySlot inputSlot, IInventorySlot outputSlot,
                            ItemStackToItemStackRecipe recipe, IInputHandler<ItemStack> input,
                            IOutputHandler<ItemStack> output) {
        this.machine = machine;
        this.inputSlot = inputSlot;
        this.outputSlot = outputSlot;
        this.recipe = recipe;
        this.input = input;
        this.output = output;
    }

    @Override public ItemStack getInput() {
        return input.getInput();
    }

    @Override public ItemStack getRecipeInput(InputIngredient<ItemStack> ingredient) {
        return input.getRecipeInput(ingredient);
    }

    @Override public int operationsCanSupport(ItemStack stack, int currentMax, int multiplier) {
        return input.operationsCanSupport(stack, currentMax, multiplier);
    }

    public IOutputHandler<ItemStack> outputHandler() {
        return new IOutputHandler<ItemStack>() {
            @Override public int operationsRoomFor(ItemStack stack, int currentMax) {
                return output.operationsRoomFor(stack, currentMax);
            }

            @Override public void handleOutput(ItemStack stack, int count) {
                complete(stack, count);
            }
        };
    }

    @Override public void use(ItemStack stack, int count) {
        consumed = ItemStack.EMPTY;
        int before = inputSlot.getCount();
        input.use(stack, count);
        if (!stack.isEmpty() && Measurements.exactBatch(before - inputSlot.getCount(), stack.getCount(), count)) {
            consumed = stack;
            operations = count;
        }
    }

    private void complete(ItemStack stack, int count) {
        ItemStack used = consumed;
        consumed = ItemStack.EMPTY;
        int before = outputSlot.getCount();
        output.handleOutput(stack, count);
        if (used.isEmpty() || operations != count || stack.isEmpty() || !(machine.getLevel() instanceof ServerWorld)
                || !Measurements.exactBatch(outputSlot.getCount() - before, stack.getCount(), count)
                || !mekanism.common.util.InventoryUtils.areItemsStackable(stack, outputSlot.getStack())) return;

        ResourceLocation id = recipeId();
        if (id == null) return;
        String task = machine instanceof TileEntityElectricMachine ? MACHINE_TASK : TASK;
        // A speed upgrade can complete more than one operation per lane in the same tick.
        for (int i = 0; i < count; i++) {
            Object token = new Object();
            Processing.record(machine, task, token, id, used, stack);
            dev.nstut.questweft.api.ResourceEvents.produced(machine, token, id, used, stack);
        }
    }

    private ResourceLocation recipeId() { return recipe.getId(); }
}
