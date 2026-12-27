package dev.nstut.questweft.mekanism.mixin;

import dev.nstut.questweft.mekanism.ChemicalEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import net.minecraft.world.item.ItemStack;
import mekanism.common.tile.machine.TileEntityChemicalOxidizer;
import mekanism.common.inventory.slot.InputInventorySlot;

@Mixin(value = TileEntityChemicalOxidizer.class, remap = false)
abstract class Oxidation {
    @Shadow private InputInventorySlot inputSlot;
    @Unique private long questweft$stock;
    @Unique private int questweft$count;
    @Unique private net.minecraft.world.item.Item questweft$input;

    @Inject(method = "onUpdateServer()Z", at = @At(value = "INVOKE",
            target = "Lmekanism/common/recipe/lookup/monitor/RecipeCacheLookupMonitor;updateAndProcess()Z"), require = 1)
    private void questweft$before(CallbackInfoReturnable<Boolean> ci) {
        questweft$stock = ((TileEntityChemicalOxidizer)(Object)this).gasTank.getStored();
        questweft$input = inputSlot.getStack().getItem();
        questweft$count = inputSlot.getCount();
    }

    @Inject(method = "onUpdateServer()Z", at = @At("RETURN"), require = 1)
    private void questweft$commit(CallbackInfoReturnable<Boolean> ci) {
        TileEntityChemicalOxidizer machine = (TileEntityChemicalOxidizer)(Object)this;
        long amount = machine.gasTank.getStored() - questweft$stock;
        int used = questweft$count - inputSlot.getCount();
        if (amount <= 0 || used <= 0) return;
        ChemicalEvents.emit(machine, true, new Object(), mekanism.api.MekanismAPI.CHEMICAL_REGISTRY.getKey(machine.gasTank.getStack().getChemical()).toString(), amount, new ItemStack(questweft$input, used));
    }
}
