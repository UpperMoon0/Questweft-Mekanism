package dev.nstut.questweft.mekanism.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.nstut.questweft.mekanism.FactoryOperation;
import java.util.function.BooleanSupplier;
import mekanism.api.recipes.ItemStackToItemStackRecipe;
import mekanism.api.recipes.cache.OneInputCachedRecipe;
import mekanism.api.recipes.inputs.IInputHandler;
import mekanism.api.recipes.outputs.IOutputHandler;
import mekanism.common.tile.factory.TileEntityItemStackToItemStackFactory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TileEntityItemStackToItemStackFactory.class, remap = false)
abstract class FactoryProcessing {
    // Wrap only Mekanism's construction of a single factory lane's cached recipe.
    @WrapOperation(
        method = "createNewCachedRecipe(Lmekanism/api/recipes/ItemStackToItemStackRecipe;I)Lmekanism/api/recipes/cache/CachedRecipe;",
        at = @At(value = "INVOKE", target = "Lmekanism/api/recipes/cache/OneInputCachedRecipe;itemToItem("
                + "Lmekanism/api/recipes/ItemStackToItemStackRecipe;Ljava/util/function/BooleanSupplier;"
                + "Lmekanism/api/recipes/inputs/IInputHandler;Lmekanism/api/recipes/outputs/IOutputHandler;)"
                + "Lmekanism/api/recipes/cache/OneInputCachedRecipe;"),
        require = 1
    )
    private OneInputCachedRecipe<?, ?, ?> questweft$observe(ItemStackToItemStackRecipe recipe,
            BooleanSupplier recheck, IInputHandler<ItemStack> input, IOutputHandler<ItemStack> output,
            Operation<OneInputCachedRecipe<?, ?, ?>> original, @Local(argsOnly = true) int index) {
        var factory = (TileEntityItemStackToItemStackFactory) (Object) this;
        var lane = ((FactoryAccess) factory).questweft$lanes()[index];
        var observer = new FactoryOperation(factory, lane.inputSlot(), lane.outputSlot(), recipe, input, output);
        var cached = original.call(recipe, recheck, observer, observer.outputHandler());
        observer.attach(cached);
        return cached;
    }
}
