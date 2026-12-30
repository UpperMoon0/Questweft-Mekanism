package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.api.Processing;
import mekanism.api.recipes.ItemStackToItemStackRecipe;
import mekanism.api.recipes.cache.CachedRecipe.OperationTracker;
import mekanism.api.recipes.ingredients.InputIngredient;
import mekanism.api.recipes.inputs.IInputHandler;
import mekanism.api.recipes.outputs.IOutputHandler;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.tile.prefab.TileEntityElectricMachine;
import mekanism.common.tile.base.TileEntityMekanism;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/** Decorates one lane. Only the actual use/output pair in finishProcessing can publish an event. */
public final class FactoryOperation implements IInputHandler<ItemStack> {
    static final String TASK = QuestweftMekanism.ID + ":factory_processing";
    static final String MACHINE_TASK = QuestweftMekanism.ID + ":machine_processing";
    private final TileEntityMekanism machine;
    private final IInventorySlot inputSlot;
    private final IInventorySlot outputSlot;
    private final ResourceLocation recipeId;
    private final IInputHandler<ItemStack> input;
    private final IOutputHandler<ItemStack> output;
    private ItemStack consumed = ItemStack.EMPTY;
    private int operations;

    private Object lane;

    /** One cache per factory lane, one monitor per standalone machine per server tick. */
    public static Object token(TileEntityMekanism machine, Object lane) {
        return machine instanceof mekanism.common.tile.factory.TileEntityFactory<?> ? lane : machine;
    }

    public void attach(Object cache) {
        lane = cache;
    }

    public FactoryOperation(TileEntityMekanism machine, IInventorySlot inputSlot, IInventorySlot outputSlot,
                            ItemStackToItemStackRecipe recipe, IInputHandler<ItemStack> input,
                            IOutputHandler<ItemStack> output) {
        this.machine = machine;
        this.inputSlot = inputSlot;
        this.outputSlot = outputSlot;
        // 10.4 exposes the actual recipe ID, including synthetic smelting recipes.
        // Keep it with the lane even if the recipe manager reloads before output commits.
        this.recipeId = recipe.getId();
        this.input = input;
        this.output = output;
    }

    @Override public ItemStack getInput() {
        return input.getInput();
    }

    @Override public ItemStack getRecipeInput(InputIngredient<ItemStack> ingredient) {
        return input.getRecipeInput(ingredient);
    }

    @Override public void calculateOperationsCanSupport(OperationTracker tracker, ItemStack stack, int multiplier) {
        input.calculateOperationsCanSupport(tracker, stack, multiplier);
    }

    // Input and output handlers both define calculateOperationsCanSupport(tracker, stack)
    // with different semantics. Keep their dispatch separate.
    public IOutputHandler<ItemStack> outputHandler() {
        return new IOutputHandler<>() {
            @Override public void calculateOperationsCanSupport(OperationTracker tracker, ItemStack stack) {
                output.calculateOperationsCanSupport(tracker, stack);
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
        if (used.isEmpty() || operations != count || stack.isEmpty() || !(machine.getLevel() instanceof ServerLevel)
                || !Measurements.exactBatch(outputSlot.getCount() - before, stack.getCount(), count)
                || !ItemStack.isSameItemSameTags(stack, outputSlot.getStack())) return;

        ResourceLocation id = recipeId;
        if (id == null) return;
        String task = machine instanceof TileEntityElectricMachine ? MACHINE_TASK : TASK;
        // A speed upgrade can complete more than one operation per lane in the same tick.
        for (int i = 0; i < count; i++) {
            Object token = i == 0 ? token(machine, lane) : new Object();
            Processing.record(machine, task, token, id, used, stack);
            Processing.recordUnits(machine, task.equals(FactoryOperation.TASK)
                    ? "questweft_mekanism:factory_output" : "questweft_mekanism:machine_output", token, id, used, stack);
            dev.nstut.questweft.api.ResourceEvents.produced(machine, token, id, used, stack);
        }
    }
}
