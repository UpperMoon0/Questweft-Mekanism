package dev.nstut.questweft.mekanism.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.nstut.questweft.mekanism.ChemicalEvents;
import mekanism.common.recipe.lookup.monitor.RecipeCacheLookupMonitor;
import mekanism.common.tile.machine.TileEntityPressurizedReactionChamber;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TileEntityPressurizedReactionChamber.class, remap = false)
abstract class Reaction {
    @org.spongepowered.asm.mixin.Shadow private mekanism.common.inventory.slot.InputInventorySlot inputSlot;

    @WrapOperation(method = "onUpdateServer", at = @At(value = "INVOKE",
            target = "Lmekanism/common/recipe/lookup/monitor/RecipeCacheLookupMonitor;updateAndProcess()Z"),
            require = 1, allow = 1)
    private boolean questweft$process(RecipeCacheLookupMonitor<?> monitor, Operation<Boolean> process) {
        var tile = (TileEntityPressurizedReactionChamber) (Object) this;
        var input = tile.inputGasTank;
        var output = tile.outputGasTank;
        long before = input.getStored();
        long previous = output.getStored();
        var chemical = input.getType().getRegistryName();
        ItemStack item = inputSlot.getStack().copy();
        var result = process.call(monitor);
        if (before > input.getStored() && item.getCount() > inputSlot.getCount())
            ChemicalEvents.conversion(tile, ChemicalEvents.name("gas", chemical), before - input.getStored(),
                    output, previous, item.copyWithCount(item.getCount() - inputSlot.getCount()));
        return result;
    }
}
