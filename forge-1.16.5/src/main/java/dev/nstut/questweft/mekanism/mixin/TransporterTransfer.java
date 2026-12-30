package dev.nstut.questweft.mekanism.mixin;

import dev.nstut.questweft.api.ResourceEvents;
import mekanism.common.content.network.transmitter.LogisticalTransporterBase;
import mekanism.common.lib.inventory.TransitRequest;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Count only the last hop to inventory. HOME is a return to the sender. */
@Mixin(value = LogisticalTransporterBase.class, remap = false)
abstract class TransporterTransfer {
    @Redirect(method = "tick", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lmekanism/common/lib/inventory/TransitRequest$SimpleTransitRequest;addToInventory(Lnet/minecraft/tileentity/TileEntity;Lnet/minecraft/util/Direction;IZ)Lmekanism/common/lib/inventory/TransitRequest$TransitResponse;"))
    private TransitRequest.TransitResponse questweft$arrived(TransitRequest.SimpleTransitRequest request,
            TileEntity receiver, Direction side, int minimum, boolean home) {
        TransitRequest.TransitResponse response = request.addToInventory(receiver, side, minimum, home);
        if (!home && !response.isEmpty())
            ResourceEvents.transferred(((LogisticalTransporterBase)(Object)this).getTransmitterTile(),
                    new Object(), response.getStack());
        return response;
    }
}
