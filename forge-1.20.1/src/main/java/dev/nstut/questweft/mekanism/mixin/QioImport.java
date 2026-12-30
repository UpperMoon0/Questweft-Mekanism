package dev.nstut.questweft.mekanism.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.nstut.questweft.api.Processing;
import mekanism.common.tile.qio.TileEntityQIOImporter;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TileEntityQIOImporter.class, remap = false)
abstract class QioImport {
    // Mekanism compares the accepted QIO quantity with the executed extraction here.
    @WrapOperation(method = "tryImport", at = @At(value = "INVOKE",
            target = "Lmekanism/common/util/InventoryUtils;areItemsStackable(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"),
            require = 1, allow = 1)
    private boolean questweft$import(ItemStack accepted, ItemStack extracted, Operation<Boolean> check) {
        boolean matches = check.call(accepted, extracted);
        if (matches && !accepted.isEmpty() && ItemStack.matches(accepted, extracted))
            Processing.recordUnits((TileEntityQIOImporter) (Object) this, "questweft_mekanism:qio_import",
                    new Object(), null, extracted, accepted);
        return matches;
    }
}
