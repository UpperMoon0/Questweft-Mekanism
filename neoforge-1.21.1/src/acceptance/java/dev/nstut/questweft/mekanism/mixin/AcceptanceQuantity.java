package dev.nstut.questweft.mekanism.mixin;

import dev.nstut.questweft.ProcessingTask;
import dev.nstut.questweft.mekanism.MekanismGameTest;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ProcessingTask.class, remap = false)
abstract class AcceptanceQuantity {
    @Inject(method = "quantity", at = @At("HEAD"), require = 1)
    private static void observe(BlockEntity source, ResourceLocation id, Object operation, ResourceLocation recipe,
                                ItemStack input, ItemStack output, String chemical, long amount, CallbackInfo ci) {
        MekanismGameTest.quantity(source, id, input, output, chemical, amount);
    }
}
