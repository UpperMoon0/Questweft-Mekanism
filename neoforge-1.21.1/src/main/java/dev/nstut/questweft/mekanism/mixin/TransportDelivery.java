package dev.nstut.questweft.mekanism.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.nstut.questweft.mekanism.ItemTransit;
import mekanism.common.content.network.transmitter.LogisticalTransporterBase;
import mekanism.common.lib.inventory.TransitRequest;
import mekanism.common.lib.inventory.TransitRequest.TransitResponse;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = LogisticalTransporterBase.class, remap = false)
abstract class TransportDelivery {
    @WrapOperation(method = "onUpdateServer", at = @At(value = "INVOKE",
            target = "Lmekanism/common/lib/inventory/TransitRequest$SimpleTransitRequest;addToInventory(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/neoforged/neoforge/items/IItemHandler;IZ)Lmekanism/common/lib/inventory/TransitRequest$TransitResponse;"),
            require = 1, allow = 1)
    private TransitResponse questweft$deliver(TransitRequest.SimpleTransitRequest request, Level level, BlockPos destination,
            IItemHandler inventory, int min, boolean home, Operation<TransitResponse> original) {
        TransitResponse result = original.call(request, level, destination, inventory, min, home);
        if (!home && !result.isEmpty()) {
            var end = ((LogisticalTransporterBase) (Object) this).getTransmitterTile();
            ItemTransit.accepted(end, ItemTransit.DELIVERY, result.getStack());
        }
        return result;
    }
}
