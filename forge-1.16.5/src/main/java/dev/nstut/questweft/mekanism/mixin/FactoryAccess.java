package dev.nstut.questweft.mekanism.mixin;

import mekanism.common.tile.factory.TileEntityFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Progress can remain nonzero while a lane is blocked. Read the actual per-lane flags instead. */
@Mixin(value = TileEntityFactory.class, remap = false)
public interface FactoryAccess {
    @Accessor("activeStates")
    boolean[] questweft$activeStates();
    @Accessor("processInfoSlots")
    mekanism.common.base.ProcessInfo[] questweft$lanes();
}
