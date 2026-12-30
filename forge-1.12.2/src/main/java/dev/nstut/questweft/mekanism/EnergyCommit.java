package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.api.ResourceEvents;
import mekanism.api.energy.IStrictEnergyStorage;
import mekanism.common.config.MekanismConfig;
import mekanism.common.integration.forgeenergy.ForgeEnergyIntegration;
import net.minecraft.tileentity.TileEntity;

/** Use the pinned FE conversion on the actual storage delta, independently of RF. */
public final class EnergyCommit {
    private EnergyCommit() {}

    static Object token(TileEntity tile) {
        if (!(tile instanceof EnergyScope)) return new Object();
        EnergyScope scope = (EnergyScope)tile;
        Object current = scope.questweft$token();
        if (current == null) return new Object();
        if (current == EnergyScope.ACTIVE) {
            current = new Object();
            scope.questweft$token(current);
        }
        return current;
    }

    public static double stored(TileEntity tile) {
        return ((IStrictEnergyStorage)tile).getEnergy();
    }

    static boolean valid(boolean disabled, double forward, double reverse, double joules) {
        return !disabled && forward > 0 && reverse > 0 && joules > 0 && Double.isFinite(forward)
                && Double.isFinite(reverse) && Double.isFinite(joules) && Double.isFinite(joules * forward);
    }

    private static int convert(TileEntity tile, double joules) {
        if (tile.getWorld() == null || tile.getWorld().isRemote) return 0;
        mekanism.common.config.GeneralConfig options = MekanismConfig.current().general;
        if (!valid(options.blacklistForge.val(), options.TO_FORGE.val(), options.FROM_FORGE.val(), joules)) return 0;
        return ForgeEnergyIntegration.toForge(joules);
    }

    public static void consumed(TileEntity tile, double before) {
        int fe = convert(tile, before - stored(tile));
        if (fe > 0) ResourceEvents.consumed(tile, token(tile), fe);
    }

    public static void generated(TileEntity tile, double before) {
        int fe = convert(tile, stored(tile) - before);
        if (fe > 0) ResourceEvents.generated(tile, token(tile), fe);
    }
}
