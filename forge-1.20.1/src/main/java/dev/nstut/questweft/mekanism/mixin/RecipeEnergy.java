package dev.nstut.questweft.mekanism.mixin;

import dev.nstut.questweft.api.ResourceEvents;
import mekanism.api.math.FloatingLong;
import mekanism.api.math.FloatingLongSupplier;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.energy.IEnergyConversionHelper;
import mekanism.api.recipes.cache.CachedRecipe;
import mekanism.common.capabilities.energy.MachineEnergyContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CachedRecipe.class, remap = false)
abstract class RecipeEnergy {
    @Unique private MachineEnergyContainer<?> questweft$energy;
    @Unique private FloatingLong questweft$before;

    @Inject(method = "setEnergyRequirements", at = @At("RETURN"), require = 1, allow = 1)
    private void questweft$source(FloatingLongSupplier rate, IEnergyContainer container, CallbackInfoReturnable<CachedRecipe<?>> cir) {
        questweft$energy = container instanceof MachineEnergyContainer<?> machine ? machine : null;
    }

    // The debit is synchronous, after the availability check and before any
    // finish callback. Cable input and slot refills happen outside this method.
    @Inject(method = "useEnergy", at = @At("HEAD"), require = 1, allow = 1)
    private void questweft$start(int operations, CallbackInfo ci) {
        if (questweft$energy != null) questweft$before = questweft$energy.getEnergy().copy();
    }

    @Inject(method = "useEnergy", at = @At("RETURN"), require = 1)
    private void questweft$spent(int operations, CallbackInfo ci) {
        if (questweft$energy == null || operations <= 0) return;
        var remaining = questweft$energy.getEnergy();
        if (questweft$before.compareTo(remaining) <= 0) return;
        var joules = questweft$before.subtract(remaining);
        var conversion = IEnergyConversionHelper.INSTANCE.feConversion();
        if (!conversion.isEnabled()) return;
        var machine = ((EnergyOwner) questweft$energy).questweft$tile();
        ResourceEvents.consumed(machine, dev.nstut.questweft.mekanism.FactoryOperation.token(machine, this),
                conversion.convertToAsLong(joules));
    }
}
