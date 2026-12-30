package dev.nstut.questweft.mekanism.mixin;

import dev.nstut.questweft.mekanism.HybridOperation;
import mekanism.api.recipes.NucleosynthesizingRecipe;
import mekanism.api.recipes.cache.CachedRecipe;
import mekanism.common.tile.base.TileEntityMekanism;
import mekanism.common.inventory.slot.InputInventorySlot;
import mekanism.common.inventory.slot.OutputInventorySlot;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = {mekanism.common.tile.machine.TileEntityAntiprotonicNucleosynthesizer.class}, remap = false)
abstract class Nucleosynthesis {
    @Shadow private InputInventorySlot inputSlot;
    @Shadow private OutputInventorySlot outputSlot;

    @Inject(method = "createNewCachedRecipe(Lmekanism/api/recipes/NucleosynthesizingRecipe;I)Lmekanism/api/recipes/cache/CachedRecipe;",
            at = @At("RETURN"), require = 1)
    private void questweft$bind(NucleosynthesizingRecipe recipe, int index, CallbackInfoReturnable<CachedRecipe<?>> cir) {
        ((HybridOperation.Listener) cir.getReturnValue()).questweft$attach(new HybridOperation(
                (TileEntityMekanism) (Object) this, false, recipe, inputSlot, outputSlot));
    }
}
