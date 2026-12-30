package dev.nstut.questweft.mekanism.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.nstut.questweft.mekanism.ChemicalEvents;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.math.FloatingLong;
import mekanism.common.recipe.lookup.monitor.RecipeCacheLookupMonitor;
import mekanism.common.tile.machine.TileEntityChemicalWasher;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TileEntityChemicalWasher.class, remap = false)
abstract class SlurryWashing {
    @WrapOperation(method = "onUpdateServer", at = @At(value = "INVOKE",
            target = "Lmekanism/common/recipe/lookup/monitor/RecipeCacheLookupMonitor;updateAndProcess(Lmekanism/api/energy/IEnergyContainer;)Lmekanism/api/math/FloatingLong;"),
            require = 1, allow = 1)
    private FloatingLong questweft$wash(RecipeCacheLookupMonitor<?> monitor, IEnergyContainer energy, Operation<FloatingLong> process) {
        var machine = (TileEntityChemicalWasher) (Object) this;
        var type = machine.inputTank.getType();
        long dirty = machine.inputTank.getStored();
        long clean = machine.outputTank.getStored();
        int water = machine.fluidTank.getFluidAmount();
        var result = process.call(monitor, energy);
        long used = dirty - machine.inputTank.getStored();
        long made = machine.outputTank.getStored() - clean;
        if (used > 0 && made > 0 && water > machine.fluidTank.getFluidAmount()) {
            Object token = new Object();
            ChemicalEvents.transfer(machine, "slurry_used", token, ChemicalEvents.name("slurry", type.getRegistryName()),
                    used, ItemStack.EMPTY);
            ChemicalEvents.transfer(machine, "slurry_cleaned", token,
                    ChemicalEvents.name("slurry", machine.outputTank.getType().getRegistryName()), made, ItemStack.EMPTY);
        }
        return result;
    }
}
