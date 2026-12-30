package dev.nstut.questweft.mekanism.mixin;

import dev.nstut.questweft.mekanism.HybridOperation;
import mekanism.api.recipes.CombinerRecipe;
import mekanism.api.recipes.cache.CachedRecipe;
import mekanism.common.tile.base.TileEntityMekanism;
import mekanism.common.inventory.slot.InputInventorySlot;
import mekanism.common.inventory.slot.OutputInventorySlot;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = mekanism.common.tile.machine.TileEntityCombiner.class, remap = false)
abstract class CombiningMachine {
    @Shadow(remap = false) InputInventorySlot mainInputSlot;
    @Shadow(remap = false) private InputInventorySlot extraInputSlot;
    @Shadow(remap = false) OutputInventorySlot outputSlot;

    @Inject(remap = false, method = "createNewCachedRecipe(Lmekanism/api/recipes/CombinerRecipe;I)Lmekanism/api/recipes/cache/CachedRecipe;",
            at = @At("RETURN"), require = 1)
    private void questweft$bind(CombinerRecipe recipe, int index, CallbackInfoReturnable<CachedRecipe<?>> cir) {
        ((HybridOperation.Listener) cir.getReturnValue()).questweft$attach(new HybridOperation(
                (TileEntityMekanism) (Object) this, false, recipe, mainInputSlot, outputSlot, extraInputSlot));
    }
}
