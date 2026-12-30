package dev.nstut.questweft.mekanism.mixin;

import dev.nstut.questweft.mekanism.FactoryOperation;
import mekanism.api.recipes.ItemStackToItemStackRecipe;
import mekanism.common.tile.factory.TileEntityItemStackToItemStackFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(value = TileEntityItemStackToItemStackFactory.class, remap = false)
abstract class FactoryProcessing {
    @ModifyArgs(
        method = "createNewCachedRecipe(Lmekanism/api/recipes/ItemStackToItemStackRecipe;I)Lmekanism/api/recipes/cache/CachedRecipe;",
        at = @At(value = "INVOKE", target = "Lmekanism/api/recipes/cache/ItemStackToItemStackCachedRecipe;<init>("
                + "Lmekanism/api/recipes/ItemStackToItemStackRecipe;"
                + "Lmekanism/api/recipes/inputs/IInputHandler;Lmekanism/api/recipes/outputs/IOutputHandler;)V"),
        require = 1
    )
    private void questweft$observe(Args args, ItemStackToItemStackRecipe recipe, int index) {
        TileEntityItemStackToItemStackFactory machine = (TileEntityItemStackToItemStackFactory) (Object) this;
        mekanism.common.base.ProcessInfo lane = ((FactoryAccess) machine).questweft$lanes()[index];
        FactoryOperation observer = new FactoryOperation(machine, lane.getInputSlot(), lane.getOutputSlot(),
                recipe, args.get(1), args.get(2));
        args.set(1, observer);
        args.set(2, observer.outputHandler());
    }
}
