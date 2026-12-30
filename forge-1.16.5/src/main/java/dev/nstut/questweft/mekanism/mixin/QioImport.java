package dev.nstut.questweft.mekanism.mixin;

import dev.nstut.questweft.api.ResourceEvents;
import mekanism.common.tile.qio.TileEntityQIOImporter;
import mekanism.common.util.InventoryUtils;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = TileEntityQIOImporter.class, remap = false)
abstract class QioImport {
    // Mekanism compares the amount accepted by the drive with the final source extraction.
    @Redirect(method = "tryImport", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lmekanism/common/util/InventoryUtils;areItemsStackable(Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemStack;)Z"))
    private boolean questweft$match(ItemStack accepted, ItemStack extracted) {
        boolean match = InventoryUtils.areItemsStackable(accepted, extracted);
        if (match && accepted.getCount() == extracted.getCount())
            ResourceEvents.transferred((TileEntityQIOImporter)(Object)this, new Object(), extracted);
        return match;
    }
}
