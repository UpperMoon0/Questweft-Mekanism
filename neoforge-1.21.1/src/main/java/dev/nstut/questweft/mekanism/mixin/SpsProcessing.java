package dev.nstut.questweft.mekanism.mixin;

import dev.nstut.questweft.mekanism.SpsWindow;
import mekanism.common.content.sps.SPSMultiblockData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SPSMultiblockData.class, remap = false)
abstract class SpsProcessing implements SpsWindow.Source {
    @Unique private SpsWindow questweft$history;
    @Unique private long questweft$before;

    @Override public SpsWindow questweft$window() {
        if (questweft$history == null) questweft$history = new SpsWindow();
        return questweft$history;
    }

    @Inject(method = "tick", at = @At("HEAD"), require = 1)
    private void questweft$start(net.minecraft.world.level.Level world, CallbackInfoReturnable<Boolean> callback) {
        questweft$window().begin(world.getGameTime());
    }

    @Inject(method = "process(J)J", at = @At("HEAD"), require = 1)
    private void questweft$beforeProcess(long operations, CallbackInfoReturnable<Long> callback) {
        questweft$before = ((SPSMultiblockData)(Object)this).outputTank.getStored();
    }

    // The return value is actual input removed. Observe output before automatic ejection.
    @Inject(method = "process(J)J", at = @At("RETURN"), require = 1)
    private void questweft$afterProcess(long operations, CallbackInfoReturnable<Long> callback) {
        long after = ((SPSMultiblockData)(Object)this).outputTank.getStored();
        questweft$window().commit(callback.getReturnValueJ(), after - questweft$before);
    }
}
