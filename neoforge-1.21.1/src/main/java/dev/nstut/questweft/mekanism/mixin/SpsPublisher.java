package dev.nstut.questweft.mekanism.mixin;

import dev.nstut.questweft.mekanism.ChemicalEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import mekanism.common.tile.prefab.TileEntityMultiblock;

@Mixin(value = TileEntityMultiblock.class, remap = false)
abstract class SpsPublisher {
    @Inject(method = "onUpdateServer()Z", at = @At("RETURN"), require = 1)
    private void questweft$publish(CallbackInfoReturnable<Boolean> ci) {
        if ((Object)this instanceof mekanism.common.tile.multiblock.TileEntitySPSCasing) {
            ChemicalEvents.publish((TileEntityMultiblock<?>)(Object)this);
        }
    }
}
