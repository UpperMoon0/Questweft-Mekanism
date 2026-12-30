package dev.nstut.questweft.mekanism.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.nstut.questweft.mekanism.ItemTransit;
import mekanism.common.content.qio.QIOFrequency;
import mekanism.common.lib.inventory.HashedItem;
import mekanism.common.tile.qio.TileEntityQIOExporter;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "mekanism.common.tile.qio.TileEntityQIOExporter$EfficientEjector", remap = false)
abstract class QioExport {
    // The destination may be a transporter. This is a dispatch, not proof of arrival.
    @WrapOperation(method = "eject", at = @At(value = "INVOKE",
            target = "Lmekanism/common/content/qio/QIOFrequency;removeByType(Lmekanism/common/lib/inventory/HashedItem;I)Lnet/minecraft/world/item/ItemStack;"),
            require = 1, allow = 1)
    private ItemStack questweft$export(QIOFrequency frequency, HashedItem type, int count,
            Operation<ItemStack> original, @Local(argsOnly = true) TileEntityQIOExporter exporter) {
        ItemStack removed = original.call(frequency, type, count);
        if (count > 0 && removed.getCount() == count && type.equals(HashedItem.raw(removed))) {
            ItemTransit.accepted(exporter, ItemTransit.EXPORT, removed);
        }
        return removed;
    }
}
