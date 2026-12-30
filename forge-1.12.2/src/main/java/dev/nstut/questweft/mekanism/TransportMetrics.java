package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.api.Metrics;
import java.util.function.ToLongFunction;
import mekanism.common.transmitters.grid.EnergyNetwork;
import mekanism.common.transmitters.grid.FluidNetwork;
import mekanism.common.transmitters.grid.GasNetwork;
import mekanism.common.transmitters.grid.InventoryNetwork;
import mekanism.common.tile.transmitter.TileEntityTransmitter;
import com.feed_the_beast.ftbquests.quest.task.TaskType;
import net.minecraftforge.event.RegistryEvent;
import net.minecraft.tileentity.TileEntity;

/** Sample the committed network containing this endpoint. Never force a network or chunk to load. */
final class TransportMetrics {
    static void register(RegistryEvent.Register<TaskType> event) {
        metric(event, "cable_nodes", EnergyNetwork.class, net -> net.transmittersSize());
        metric(event, "cable_capacity", EnergyNetwork.class, net -> Quantities.whole(net.getCapacityAsDouble()));
        metric(event, "cable_energy", EnergyNetwork.class, net -> Quantities.whole(net.getBuffer().amount));
        metric(event, "pipe_nodes", FluidNetwork.class, net -> net.transmittersSize());
        metric(event, "pipe_capacity", FluidNetwork.class, net -> net.getCapacity());
        metric(event, "pipe_fluid", FluidNetwork.class, net -> net.getBuffer() == null ? 0 : net.getBuffer().amount);
        metric(event, "pipe_transfer", FluidNetwork.class, net -> net.prevTransferAmount);
        metric(event, "tube_nodes", GasNetwork.class, net -> net.transmittersSize());
        metric(event, "tube_capacity", GasNetwork.class, net -> net.getCapacity());
        metric(event, "tube_chemical", GasNetwork.class, net -> net.getBuffer() == null ? 0 : net.getBuffer().amount);
        metric(event, "tube_transfer", GasNetwork.class, net -> net.prevTransferAmount);
        metric(event, "transporter_nodes", InventoryNetwork.class, net -> net.transmittersSize());
        metric(event, "transporter_insertions", InventoryNetwork.class, TransportFlow::read);
    }

    private static <N> void metric(RegistryEvent.Register<TaskType> event, String name, Class<N> type, ToLongFunction<N> read) {
        Metrics.register(event, "questweft_mekanism:" + name, "minecraft:items/redstone_dust", (source, filter) -> {
            N current = network(source, type);
            return current == null || !filter.isEmpty() ? -1 : read.applyAsLong(current);
        }, source -> network(source, type));
    }

    private static <N> N network(TileEntity source, Class<N> type) {
        if (!(source instanceof TileEntityTransmitter)) return null;
        TileEntityTransmitter<?, ?, ?> tile = (TileEntityTransmitter<?, ?, ?>) source;
        if (!tile.getTransmitter().isValid() || !tile.getTransmitter().hasTransmitterNetwork()) return null;
        mekanism.api.transmitters.DynamicNetwork<?, ?, ?> net = tile.getTransmitter().getTransmitterNetwork();
        return type.isInstance(net) && net.getTransmitters().contains(tile.getTransmitter()) ? type.cast(net) : null;
    }
}
