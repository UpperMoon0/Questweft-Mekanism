package dev.nstut.questweft.mekanism.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.nstut.questweft.mekanism.ItemTransit;
import java.util.List;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.tile.machine.TileEntityDigitalMiner;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TileEntityDigitalMiner.class, remap = false)
abstract class MinerOutput {
    // Only tryMineBlock calls add after replacement. Overflow retries use a separate method.
    @WrapOperation(method = "add(Ljava/util/List;)V", at = @At(value = "INVOKE",
            target = "Lmekanism/common/util/InventoryUtils;insertItem(Ljava/util/List;Lnet/minecraft/world/item/ItemStack;Lmekanism/api/Action;Lmekanism/api/AutomationType;)Lnet/minecraft/world/item/ItemStack;"),
            require = 1, allow = 1)
    private ItemStack questweft$mine(List<IInventorySlot> slots, ItemStack offered, Action action, AutomationType automation,
            Operation<ItemStack> original) {
        ItemStack rejected = original.call(slots, offered, action, automation);
        int accepted = offered.getCount() - rejected.getCount();
        if (action.execute() && automation == AutomationType.INTERNAL && accepted > 0
                && (rejected.isEmpty() || ItemStack.isSameItemSameComponents(offered, rejected))) {
            ItemTransit.accepted((TileEntityDigitalMiner) (Object) this, ItemTransit.MINED, offered.copyWithCount(accepted));
        }
        return rejected;
    }
}
