package dev.nstut.questweft.mekanism.mixin;

import dev.nstut.questweft.api.ResourceEvents;
import mekanism.common.content.qio.QIOFrequency;
import mekanism.common.lib.inventory.HashedItem;
import mekanism.common.tile.qio.TileEntityQIOExporter;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "mekanism.common.tile.qio.TileEntityQIOExporter$EfficientEjector", remap = false)
abstract class QioExport {
    @Shadow @Final private TileEntityQIOExporter this$0;

    // Only after the adjacent inventory accepted items and the frequency removed those exact units.
    @Redirect(method = "eject", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lmekanism/common/content/qio/QIOFrequency;removeByType(Lmekanism/common/lib/inventory/HashedItem;I)Lnet/minecraft/item/ItemStack;"))
    private ItemStack questweft$removed(QIOFrequency frequency, HashedItem item, int accepted) {
        ItemStack removed = frequency.removeByType(item, accepted);
        if (!removed.isEmpty() && removed.getCount() == accepted && item.equals(HashedItem.raw(removed)))
            ResourceEvents.transferred(this$0, new Object(), removed);
        return removed;
    }
}
