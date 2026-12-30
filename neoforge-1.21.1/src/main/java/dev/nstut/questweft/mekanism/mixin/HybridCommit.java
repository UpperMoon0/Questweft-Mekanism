package dev.nstut.questweft.mekanism.mixin;

import dev.nstut.questweft.mekanism.HybridOperation;
import mekanism.api.recipes.cache.CachedRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CachedRecipe.class, remap = false)
abstract class HybridCommit implements HybridOperation.Listener {
    @Unique private HybridOperation questweft$hybrid;

    @Override public void questweft$attach(HybridOperation operation) {
        questweft$hybrid = operation;
    }

    // process invokes useResources on intermediate ticks and finishProcessing on the final one.
    @Inject(method = "process()V", at = @At(value = "INVOKE",
            target = "Lmekanism/api/recipes/cache/CachedRecipe;useResources(I)V"), require = 1, allow = 1)
    private void questweft$beforeDebit(CallbackInfo ci) {
        if (questweft$hybrid != null) questweft$hybrid.beforeDebit();
    }

    @Inject(method = "process()V", at = @At(value = "INVOKE",
            target = "Lmekanism/api/recipes/cache/CachedRecipe;useResources(I)V", shift = At.Shift.AFTER), require = 1, allow = 1)
    private void questweft$afterDebit(CallbackInfo ci) {
        if (questweft$hybrid != null) questweft$hybrid.afterDebit(this);
    }

    @ModifyArg(method = "process()V", at = @At(value = "INVOKE",
            target = "Lmekanism/api/recipes/cache/CachedRecipe;finishProcessing(I)V"), index = 0, require = 1, allow = 1)
    private int questweft$before(int operations) {
        if (questweft$hybrid != null) questweft$hybrid.before(operations);
        return operations;
    }

    @Inject(method = "process()V", at = @At(value = "INVOKE",
            target = "Lmekanism/api/recipes/cache/CachedRecipe;finishProcessing(I)V", shift = At.Shift.AFTER), require = 1, allow = 1)
    private void questweft$after(CallbackInfo ci) {
        if (questweft$hybrid != null) questweft$hybrid.after(this);
    }
}
