package dev.nstut.questweft.mekanism.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.nstut.questweft.mekanism.ChemicalEvents;
import mekanism.common.inventory.slot.InputInventorySlot;
import mekanism.common.recipe.lookup.monitor.RecipeCacheLookupMonitor;
import mekanism.common.tile.machine.TileEntityChemicalDissolutionChamber;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TileEntityChemicalDissolutionChamber.class, remap = false)
abstract class Dissolution {
    @Shadow InputInventorySlot inputSlot;

    @WrapOperation(method = "onUpdateServer", at = @At(value = "INVOKE",
            target = "Lmekanism/common/recipe/lookup/monitor/RecipeCacheLookupMonitor;updateAndProcess()Z"),
            require = 1, allow = 1)
    private boolean questweft$dissolve(RecipeCacheLookupMonitor<?> monitor, Operation<Boolean> original) {
        var machine = (TileEntityChemicalDissolutionChamber) (Object) this;
        if (inputSlot.isEmpty()) return original.call(monitor);
        var reagent = machine.injectTank;
        var acid = reagent.getStack().getChemical();
        long before = reagent.getStored();
        long initial = machine.outputTank.getStored();
        var item = inputSlot.getStack().getItem();
        int quantity = inputSlot.getCount();
        boolean result = original.call(monitor);
        long spent = before - reagent.getStored();
        long produced = machine.outputTank.getStored() - initial;
        if (spent > 0 && (reagent.isEmpty() || reagent.getStack().getChemical() == acid))
            ChemicalEvents.commit(machine, ChemicalEvents.GAS, machine, acid, spent, item.getDefaultInstance());
        // A variable-usage recipe may make its last chemical debit before the final tick.
        if (produced > 0 && inputSlot.getCount() < quantity)
            ChemicalEvents.commit(machine, ChemicalEvents.SLURRY, machine, machine.outputTank.getStack().getChemical(),
                    produced, new ItemStack(item, quantity - inputSlot.getCount()));
        return result;
    }
}
