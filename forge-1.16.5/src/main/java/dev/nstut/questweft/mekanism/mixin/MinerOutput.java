package dev.nstut.questweft.mekanism.mixin;

import dev.nstut.questweft.api.Processing;
import dev.nstut.questweft.api.ResourceEvents;
import mekanism.api.Action;
import mekanism.api.inventory.AutomationType;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.tile.machine.TileEntityDigitalMiner;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Digital Miner.add receives drops only after the replacement succeeded. */
@Mixin(value = TileEntityDigitalMiner.class, remap = false)
abstract class MinerOutput {
    @Unique private Object questweft$block;

    // One broken block may generate several drops, each spread over multiple slots.
    @Inject(method = "add", at = @At("HEAD"), require = 1, allow = 1)
    private void questweft$begin(CallbackInfo ci) {
        questweft$block = new Object();
    }

    @Redirect(method = "add", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lmekanism/api/inventory/IInventorySlot;insertItem(Lnet/minecraft/item/ItemStack;Lmekanism/api/Action;Lmekanism/api/inventory/AutomationType;)Lnet/minecraft/item/ItemStack;"))
    private ItemStack questweft$mined(IInventorySlot slot, ItemStack offered, Action action, AutomationType mode) {
        ItemStack result = offered.copy();
        int before = slot.getCount();
        ItemStack rest = slot.insertItem(offered, action, mode);
        result.shrink(rest.getCount());
        if (action.execute() && !result.isEmpty() && result.getCount() == slot.getCount() - before)
            ResourceEvents.produced((TileEntityDigitalMiner)(Object)this, Processing.part(questweft$block), null, ItemStack.EMPTY, result);
        return rest;
    }
}
