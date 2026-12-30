package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.api.Processing;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import mekanism.api.recipes.ItemStackToItemStackRecipe;
import mekanism.api.recipes.cache.CachedRecipe.OperationTracker;
import mekanism.api.recipes.ingredients.InputIngredient;
import mekanism.api.recipes.inputs.IInputHandler;
import mekanism.api.recipes.outputs.IOutputHandler;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.tile.prefab.TileEntityElectricMachine;
import mekanism.common.tile.base.TileEntityMekanism;
import mekanism.common.tile.factory.TileEntityItemStackToItemStackFactory;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

/** Decorates one lane. Only the actual use/output pair in finishProcessing can publish an event. */
public final class FactoryOperation implements IInputHandler<ItemStack> {
    static final String TASK = QuestweftMekanism.ID + ":factory_processing";
    static final String MACHINE_TASK = QuestweftMekanism.ID + ":machine_processing";
    private final TileEntityMekanism machine;
    private final IInventorySlot inputSlot;
    private final IInventorySlot outputSlot;
    private final ItemStackToItemStackRecipe recipe;
    private final IInputHandler<ItemStack> input;
    private final IOutputHandler<ItemStack> output;
    private ItemStack consumed = ItemStack.EMPTY;
    private int operations;
    private Object lane;

    public void attach(Object cachedRecipe) {
        lane = cachedRecipe;
    }

    // One process call per lane per tick. The first result shares the lane debit.
    // Distinct lanes and additional operations must remain separately creditable.
    public static Object token(TileEntityMekanism machine, Object lane) {
        return machine instanceof mekanism.common.tile.factory.TileEntityFactory<?> ? lane : machine;
    }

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
                || !ItemStack.isSameItemSameComponents(stack, outputSlot.getStack())) return;

        ResourceLocation id = recipeId();
        if (id == null) return;
        String task = machine instanceof TileEntityElectricMachine ? MACHINE_TASK : TASK;
        // A speed upgrade can complete more than one operation per lane in the same tick.
        for (int i = 0; i < count; i++) {
            Object token = i == 0 ? token(machine, lane) : new Object();
            Processing.record(machine, task, token, id, used, stack);
            dev.nstut.questweft.api.ResourceEvents.produced(machine, token, id, used, stack);
        }
    }

    // Mekanism replaces its immutable recipe list on reload, including synthetic vanilla smelting recipes.
    // Index each of the three factory types only once per list, on the server thread.
    private record Index(List<RecipeHolder<ItemStackToItemStackRecipe>> list,
                         Map<ItemStackToItemStackRecipe, ResourceLocation> ids) {}
    private static final Map<Object, Index> INDEXES = new IdentityHashMap<>();

    static void clearIndexes() {
        INDEXES.clear();
    }

    private ResourceLocation recipeId() {
        var type = machine instanceof TileEntityItemStackToItemStackFactory factory
                ? factory.getRecipeType() : ((TileEntityElectricMachine) machine).getRecipeType();
        var list = type.getRecipes(machine.getLevel());
        Index index = INDEXES.get(type);
        if (index == null || index.list != list) {
            index = new Index(list, new IdentityHashMap<>());
            for (var holder : list) index.ids.put(holder.value(), holder.id());
            INDEXES.put(type, index);
        }
        return index.ids.get(recipe);
    }
}
