package dev.nstut.questweft.mekanism.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.nstut.questweft.mekanism.ItemTransit;
import dev.nstut.questweft.api.Processing;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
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
            Operation<ItemStack> original, @Share("drops") LocalRef<List<ItemStack>> drops) {
        ItemStack rejected = original.call(slots, offered, action, automation);
        int accepted = offered.getCount() - rejected.getCount();
        if (action.execute() && automation == AutomationType.INTERNAL && accepted > 0
                && (rejected.isEmpty() || ItemStack.isSameItemSameComponents(offered, rejected))) {
            if (drops.get() == null) drops.set(new java.util.ArrayList<>());
            drops.get().add(offered.copyWithCount(accepted));
        }
        return rejected;
    }

    // All stacks from one replaced block share one eligibility snapshot.
    @Inject(method = "add(Ljava/util/List;)V", at = @At("TAIL"), require = 1, allow = 1)
    private void questweft$publish(List<ItemStack> stacks, CallbackInfo ci,
            @Share("drops") LocalRef<List<ItemStack>> drops) {
        if (drops.get() != null) Processing.recordBatch((TileEntityDigitalMiner) (Object) this,
                ItemTransit.MINED.toString(), new Object(), drops.get());
    }
}
