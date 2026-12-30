package dev.nstut.questweft.mekanism.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.nstut.questweft.mekanism.ChemicalEvents;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.math.FloatingLong;
import mekanism.common.recipe.lookup.monitor.RecipeCacheLookupMonitor;
import mekanism.common.tile.machine.TileEntityIsotopicCentrifuge;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TileEntityIsotopicCentrifuge.class, remap = false)
abstract class Centrifuging {
    @WrapOperation(method = "onUpdateServer", at = @At(value = "INVOKE",
            target = "Lmekanism/common/recipe/lookup/monitor/RecipeCacheLookupMonitor;updateAndProcess(Lmekanism/api/energy/IEnergyContainer;)Lmekanism/api/math/FloatingLong;"),
            require = 1, allow = 1)
    private FloatingLong questweft$process(RecipeCacheLookupMonitor<?> monitor, IEnergyContainer energy, Operation<FloatingLong> process) {
        var tile = (TileEntityIsotopicCentrifuge) (Object) this;
        var input = tile.inputTank;
        var output = tile.outputTank;
        long before = input.getStored();
        long previous = output.getStored();
        var chemical = input.getType().getRegistryName();
        var result = process.call(monitor, energy);
        if (before > input.getStored())
            ChemicalEvents.conversion(tile, ChemicalEvents.name("gas", chemical), before - input.getStored(),
                    output, previous, ItemStack.EMPTY);
        return result;
    }
}
