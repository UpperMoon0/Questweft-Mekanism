package dev.nstut.questweft.mekanism.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Shadow;
import mekanism.common.inventory.slot.InputInventorySlot;
import mekanism.common.inventory.slot.OutputInventorySlot;
import dev.nstut.questweft.mekanism.FactoryOperation;
import java.util.function.BooleanSupplier;
import mekanism.api.recipes.ItemStackToItemStackRecipe;
import mekanism.api.recipes.cache.OneInputCachedRecipe;
import mekanism.api.recipes.inputs.IInputHandler;
import mekanism.api.recipes.outputs.IOutputHandler;
import mekanism.common.tile.prefab.TileEntityElectricMachine;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TileEntityElectricMachine.class, remap = false)
abstract class MachineProcessing {
    @Shadow InputInventorySlot inputSlot;
    @Shadow OutputInventorySlot outputSlot;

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
            Operation<OneInputCachedRecipe<?, ?, ?>> original) {
        var machine = (TileEntityElectricMachine) (Object) this;
        var observer = new FactoryOperation(machine, inputSlot, outputSlot, recipe, input, output);
        return original.call(recipe, recheck, observer, observer.outputHandler());
    }
}
