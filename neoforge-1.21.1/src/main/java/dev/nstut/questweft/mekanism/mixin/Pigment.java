package dev.nstut.questweft.mekanism.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.nstut.questweft.mekanism.ChemicalEvents;
import mekanism.common.recipe.lookup.monitor.RecipeCacheLookupMonitor;
import mekanism.common.tile.machine.TileEntityPigmentExtractor;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TileEntityPigmentExtractor.class, remap = false)
abstract class Pigment {
    @WrapOperation(method = "onUpdateServer", at = @At(value = "INVOKE",
            target = "Lmekanism/common/recipe/lookup/monitor/RecipeCacheLookupMonitor;updateAndProcess()Z"),
            require = 1, allow = 1)
    private boolean questweft$extract(RecipeCacheLookupMonitor<?> monitor, Operation<Boolean> original) {
        var machine = (TileEntityPigmentExtractor) (Object) this;
        var input = machine.getInputSlot();
        var item = input.getStack().getItem();
        int before = input.getCount();
        long previous = machine.pigmentTank.getStored();
        boolean result = original.call(monitor);
        long made = machine.pigmentTank.getStored() - previous;
        int used = before - input.getCount();
        if (used > 0 && made > 0) {
            ChemicalEvents.commit(machine, ChemicalEvents.PIGMENT, machine, machine.pigmentTank.getStack().getChemical(),
                    made, new ItemStack(item, used));
        }
        return result;
    }
}
