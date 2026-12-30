package dev.nstut.questweft.mekanism.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.nstut.questweft.mekanism.ChemicalEvents;
import mekanism.common.inventory.slot.InputInventorySlot;
import mekanism.common.recipe.lookup.monitor.RecipeCacheLookupMonitor;
import mekanism.common.tile.machine.TileEntityPigmentExtractor;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TileEntityPigmentExtractor.class, remap = false)
abstract class PigmentExtraction {
    @Shadow InputInventorySlot inputSlot;

    @WrapOperation(method = "onUpdateServer", at = @At(value = "INVOKE",
            target = "Lmekanism/common/recipe/lookup/monitor/RecipeCacheLookupMonitor;updateAndProcess()Z"),
            require = 1, allow = 1)
    private boolean questweft$extract(RecipeCacheLookupMonitor<?> monitor, Operation<Boolean> process) {
        var machine = (TileEntityPigmentExtractor) (Object) this;
        long before = machine.pigmentTank.getStored();
        int count = inputSlot.getCount();
        var input = inputSlot.getStack().getItem();
        boolean result = process.call(monitor);
        long made = machine.pigmentTank.getStored() - before;
        int used = count - inputSlot.getCount();
        if (made > 0 && used > 0)
            ChemicalEvents.transfer(machine, "pigment_extracted", new Object(),
                    ChemicalEvents.name("pigment", machine.pigmentTank.getType().getRegistryName()),
                    made, new ItemStack(input, used));
        return result;
    }
}
