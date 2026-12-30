package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.api.Metrics;
import java.util.function.ToLongFunction;
import mekanism.common.content.network.EnergyNetwork;
import mekanism.common.content.network.FluidNetwork;
import mekanism.common.content.network.BoxedChemicalNetwork;
import mekanism.common.content.network.InventoryNetwork;
import mekanism.common.tile.transmitter.TileEntityTransmitter;
import net.minecraft.tileentity.TileEntity;

/** Sample the committed network containing this endpoint. Never force a network or chunk to load. */
final class TransportMetrics {
    static void register() {
        metric("cable_nodes", EnergyNetwork.class, net -> net.transmittersSize());
        metric("cable_capacity", EnergyNetwork.class, net -> net.getCapacityAsFloatingLong().longValue());
        metric("cable_energy", EnergyNetwork.class, net -> net.getBuffer().longValue());
        metric("pipe_nodes", FluidNetwork.class, net -> net.transmittersSize());
        metric("pipe_capacity", FluidNetwork.class, net -> net.getCapacityAsInt());
        metric("pipe_fluid", FluidNetwork.class, net -> net.getBuffer().getAmount());
        metric("pipe_transfer", FluidNetwork.class, net -> net.getPrevTransferAmount());
        metric("tube_nodes", BoxedChemicalNetwork.class, net -> net.transmittersSize());
        metric("tube_capacity", BoxedChemicalNetwork.class, net -> net.getCapacity());
        metric("tube_chemical", BoxedChemicalNetwork.class, net -> net.getBuffer().getChemicalStack().getAmount());
        metric("tube_transfer", BoxedChemicalNetwork.class, net -> net.getPrevTransferAmount());
        metric("transporter_nodes", InventoryNetwork.class, net -> net.transmittersSize());
    }

    private static <N> void metric(String name, Class<N> type, ToLongFunction<N> read) {
        dev.nstut.questweft.api.EditorRules.noFilter("questweft_mekanism:" + name);
        Metrics.register("questweft_mekanism:" + name, "minecraft:item/redstone", (source, filter) -> {
            N current = network(source, type);
            if (current == null) return -1;
            return filter.isEmpty() ? read.applyAsLong(current) : Metrics.unavailable(Metrics.Failure.FILTER);
        }, source -> network(source, type));
    }

    private static <N> N network(TileEntity source, Class<N> type) {
        if (!(source instanceof TileEntityTransmitter)) return null;
        TileEntityTransmitter tile = (TileEntityTransmitter) source;
        if (!tile.getTransmitter().isValid() || !tile.getTransmitter().hasTransmitterNetwork()) return Metrics.absent(Metrics.Failure.NETWORK);
        mekanism.common.lib.transmitter.DynamicNetwork<?, ?, ?> net = tile.getTransmitter().getTransmitterNetwork();
        return type.isInstance(net) && net.getTransmitters().contains(tile.getTransmitter()) ? type.cast(net) : null;
    }
}
