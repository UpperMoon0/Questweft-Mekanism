package dev.nstut.questweft.mekanism.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.nstut.questweft.api.Processing;
import mekanism.common.content.qio.QIOFrequency;
import mekanism.common.lib.inventory.HashedItem;
import mekanism.common.tile.qio.TileEntityQIOExporter;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "mekanism.common.tile.qio.TileEntityQIOExporter$EfficientEjector", remap = false)
abstract class QioExport {
    @Shadow @Final private TileEntityQIOExporter this$0;

    // The exporter totals accepted destination inserts per type before debiting the drive.
    @WrapOperation(method = "eject", at = @At(value = "INVOKE",
            target = "Lmekanism/common/content/qio/QIOFrequency;removeByType(Lmekanism/common/lib/inventory/HashedItem;I)Lnet/minecraft/world/item/ItemStack;"),
            require = 1, allow = 1)
    private ItemStack questweft$export(QIOFrequency frequency, HashedItem type, int accepted, Operation<ItemStack> debit) {
        ItemStack removed = debit.call(frequency, type, accepted);
        if (accepted > 0 && ItemStack.matches(type.createStack(accepted), removed))
            Processing.recordUnits(this$0, "questweft_mekanism:qio_export", new Object(), null, removed, removed);
        return removed;
    }
}
