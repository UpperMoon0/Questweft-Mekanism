package dev.nstut.questweft.mekanism.mixin;

import dev.nstut.questweft.api.Processing;
import dev.nstut.questweft.mekanism.MekanismGameTest;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Processing.class, remap = false)
abstract class AcceptanceProcessing {
    @Inject(method = "record", at = @At("HEAD"), require = 1)
    private static void observe(BlockEntity source, String id, Object operation, ResourceLocation recipe,
                                ItemStack input, ItemStack output, CallbackInfo ci) {
        MekanismGameTest.observe(source, id, operation, recipe, input, output);
    }
}
