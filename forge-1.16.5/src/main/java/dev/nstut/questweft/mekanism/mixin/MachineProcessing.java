package dev.nstut.questweft.mekanism.mixin;

import dev.nstut.questweft.mekanism.FactoryOperation;
import mekanism.api.recipes.ItemStackToItemStackRecipe;
import mekanism.common.tile.prefab.TileEntityElectricMachine;
import org.spongepowered.asm.mixin.Shadow;
import mekanism.common.inventory.slot.InputInventorySlot;
import mekanism.common.inventory.slot.OutputInventorySlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(value = TileEntityElectricMachine.class, remap = false)
abstract class MachineProcessing {
    @Shadow private InputInventorySlot inputSlot;
    @Shadow private OutputInventorySlot outputSlot;

    @ModifyArgs(
        method = "createNewCachedRecipe(Lmekanism/api/recipes/ItemStackToItemStackRecipe;I)Lmekanism/api/recipes/cache/CachedRecipe;",
        at = @At(value = "INVOKE", target = "Lmekanism/api/recipes/cache/ItemStackToItemStackCachedRecipe;<init>("
                + "Lmekanism/api/recipes/ItemStackToItemStackRecipe;"
                + "Lmekanism/api/recipes/inputs/IInputHandler;Lmekanism/api/recipes/outputs/IOutputHandler;)V"),
        require = 1
    )
    private void questweft$observe(Args args, ItemStackToItemStackRecipe recipe, int index) {
        TileEntityElectricMachine machine = (TileEntityElectricMachine) (Object) this;
        FactoryOperation observer = new FactoryOperation(machine, inputSlot, outputSlot,
                recipe, args.get(1), args.get(2));
        args.set(1, observer);
        args.set(2, observer.outputHandler());
    }
}
