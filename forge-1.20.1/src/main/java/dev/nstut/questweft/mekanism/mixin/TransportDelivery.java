package dev.nstut.questweft.mekanism.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.nstut.questweft.api.Processing;
import mekanism.common.content.network.transmitter.LogisticalTransporterBase;
import mekanism.common.lib.inventory.TransitRequest;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = LogisticalTransporterBase.class, remap = false)
abstract class TransportDelivery {
    @WrapOperation(method = "onUpdateServer", at = @At(value = "INVOKE",
            target = "Lmekanism/common/lib/inventory/TransitRequest$SimpleTransitRequest;addToInventory(Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/core/Direction;IZ)Lmekanism/common/lib/inventory/TransitRequest$TransitResponse;"),
            require = 1, allow = 1)
    private TransitRequest.TransitResponse questweft$deliver(TransitRequest.SimpleTransitRequest request,
            BlockEntity destination, Direction side, int min, boolean home,
            Operation<TransitRequest.TransitResponse> insert) {
        var response = insert.call(request, destination, side, min, home);
        if (!home && !response.isEmpty()) {
            var source = ((LogisticalTransporterBase) (Object) this).getTransmitterTile();
            ItemStack delivered = response.getStack();
            Processing.recordUnits(source, "questweft_mekanism:transporter_delivery",
                    new Object(), null, delivered, delivered);
        }
        return response;
    }
}
