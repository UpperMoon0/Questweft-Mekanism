package dev.nstut.questweft.mekanism.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.nstut.questweft.mekanism.ItemTransit;
import mekanism.common.tile.qio.TileEntityQIOImporter;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TileEntityQIOImporter.class, remap = false)
abstract class QioImport {
    // The second extraction debits exactly the amount accepted by QIOFrequency.addItem.
    @WrapOperation(method = "tryImport", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/neoforged/neoforge/items/IItemHandler;extractItem(IIZ)Lnet/minecraft/world/item/ItemStack;"),
            require = 1, allow = 1)
    private ItemStack questweft$import(IItemHandler source, int slot, int count, boolean simulate,
            Operation<ItemStack> original, @Local(ordinal = 1) ItemStack used) {
        ItemStack actual = original.call(source, slot, count, simulate);
        if (!simulate && count > 0 && actual.getCount() == count && ItemStack.isSameItemSameComponents(actual, used)) {
            ItemTransit.accepted((TileEntityQIOImporter) (Object) this, ItemTransit.IMPORT, actual);
        }
        return actual;
    }
}
