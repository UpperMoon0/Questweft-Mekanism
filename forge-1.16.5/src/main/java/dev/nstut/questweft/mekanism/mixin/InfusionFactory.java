package dev.nstut.questweft.mekanism.mixin;

import dev.nstut.questweft.mekanism.HybridOperation;
import mekanism.api.recipes.MetallurgicInfuserRecipe;
import mekanism.api.recipes.cache.CachedRecipe;
import mekanism.common.tile.base.TileEntityMekanism;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = {mekanism.common.tile.factory.TileEntityMetallurgicInfuserFactory.class}, remap = false)
abstract class InfusionFactory {
    @Inject(method = "createNewCachedRecipe(Lmekanism/api/recipes/MetallurgicInfuserRecipe;I)Lmekanism/api/recipes/cache/CachedRecipe;",
            at = @At("RETURN"), require = 1)
    private void questweft$bind(MetallurgicInfuserRecipe recipe, int index, CallbackInfoReturnable<CachedRecipe<?>> cir) {
        mekanism.common.base.ProcessInfo lane = ((FactoryAccess) this).questweft$lanes()[index];
        ((HybridOperation.Listener) cir.getReturnValue()).questweft$attach(new HybridOperation(
                (TileEntityMekanism) (Object) this, true, recipe, lane.getInputSlot(), lane.getOutputSlot()));
    }
}
