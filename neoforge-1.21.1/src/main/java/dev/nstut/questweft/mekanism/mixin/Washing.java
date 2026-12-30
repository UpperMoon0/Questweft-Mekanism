package dev.nstut.questweft.mekanism.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.nstut.questweft.mekanism.ChemicalEvents;
import mekanism.api.energy.IEnergyContainer;
import mekanism.common.recipe.lookup.monitor.RecipeCacheLookupMonitor;
import mekanism.common.tile.machine.TileEntityChemicalWasher;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TileEntityChemicalWasher.class, remap = false)
abstract class Washing {
    // Isolate the recipe call from slot refills, container draining and auto-ejection.
    @WrapOperation(method = "onUpdateServer", at = @At(value = "INVOKE",
            target = "Lmekanism/common/recipe/lookup/monitor/RecipeCacheLookupMonitor;updateAndProcess(Lmekanism/api/energy/IEnergyContainer;)J"),
            require = 1, allow = 1)
    private long questweft$wash(RecipeCacheLookupMonitor<?> monitor, IEnergyContainer energy, Operation<Long> original) {
        var machine = (TileEntityChemicalWasher) (Object) this;
        var source = machine.inputTank;
        if (source.isEmpty()) return original.call(monitor, energy);
        var dirty = source.getStack().getChemical();
        long before = source.getStored();
        int fluid = machine.fluidTank.getFluidAmount();
        long previous = machine.outputTank.getStored();
        long result = original.call(monitor, energy);
        long consumed = before - source.getStored();
        long made = machine.outputTank.getStored() - previous;
        if (consumed > 0 && made > 0 && machine.fluidTank.getFluidAmount() < fluid) {
            ChemicalEvents.commit(machine, ChemicalEvents.WASH_INPUT, machine, dirty, consumed, ItemStack.EMPTY);
            ChemicalEvents.commit(machine, ChemicalEvents.WASH_OUTPUT, machine, machine.outputTank.getStack().getChemical(), made, ItemStack.EMPTY);
        }
        return result;
    }
}
