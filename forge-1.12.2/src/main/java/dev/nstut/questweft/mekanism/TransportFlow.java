package dev.nstut.questweft.mekanism;

import java.util.Map;
import java.util.WeakHashMap;
import mekanism.common.content.transporter.TransitRequest;
import mekanism.common.content.transporter.TransitRequest.TransitResponse;
import mekanism.common.transmitters.TransporterImpl;
import mekanism.common.transmitters.grid.InventoryNetwork;
import mekanism.common.util.InventoryUtils;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;

/** Server-thread gross insertions, including return-to-origin deliveries. */
public final class TransportFlow {
    public interface Installed {}
    private static final Map<InventoryNetwork, DeliveryWindow> WINDOWS = new WeakHashMap<>();
    private TransportFlow() {}

    public static TransitResponse insert(TileEntity destination, TransitRequest request, EnumFacing side,
                                         boolean force, TransporterImpl lastHop) {
        TransitResponse result = InventoryUtils.putStackInInventory(destination, request, side, force);
        if (!result.isEmpty() && lastHop.isValid() && lastHop.hasTransmitterNetwork()) {
            InventoryNetwork network = lastHop.getTransmitterNetwork();
            if (network.getTransmitters().contains(lastHop) && network.getWorld() != null && !network.getWorld().isRemote)
                WINDOWS.computeIfAbsent(network, ignored -> new DeliveryWindow())
                        .add(network.getWorld().getTotalWorldTime(), result.getSendingAmount());
        }
        return result;
    }

    static long read(InventoryNetwork network) {
        if (!Installed.class.isAssignableFrom(TransporterImpl.class) || network.getWorld() == null) return -1;
        DeliveryWindow window = WINDOWS.get(network);
        return window == null ? 0 : window.read(network.getWorld().getTotalWorldTime());
    }
}
