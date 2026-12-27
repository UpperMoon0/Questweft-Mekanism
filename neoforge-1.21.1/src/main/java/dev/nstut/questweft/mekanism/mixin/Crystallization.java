package dev.nstut.questweft.mekanism.mixin;

import dev.nstut.questweft.mekanism.ChemicalEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import net.minecraft.world.item.ItemStack;
import dev.nstut.questweft.api.ResourceEvents;
import mekanism.api.chemical.IChemicalTank;
import mekanism.common.tile.machine.TileEntityChemicalCrystallizer;
import mekanism.common.inventory.slot.OutputInventorySlot;

@Mixin(value = TileEntityChemicalCrystallizer.class, remap = false)
abstract class Crystallization {
    @Shadow private OutputInventorySlot outputSlot;
    @Unique private long questweft$stock;
    @Unique private int questweft$count;
    @Unique private IChemicalTank questweft$tank;
    @Unique private net.minecraft.resources.ResourceLocation questweft$chemical;

    @Inject(method = "onUpdateServer()Z", at = @At(value = "INVOKE",
            target = "Lmekanism/common/recipe/lookup/monitor/RecipeCacheLookupMonitor;updateAndProcess()Z"), require = 1)
    private void questweft$before(CallbackInfoReturnable<Boolean> ci) {
        TileEntityChemicalCrystallizer machine = (TileEntityChemicalCrystallizer)(Object)this;
        IChemicalTank tank = machine.inputTank;
        questweft$tank = tank;
        questweft$stock = tank.getStored();
        questweft$chemical = tank.isEmpty() ? null : mekanism.api.MekanismAPI.CHEMICAL_REGISTRY.getKey(tank.getStack().getChemical());
        questweft$count = outputSlot.getCount();
    }

    @Inject(method = "onUpdateServer()Z", at = @At("RETURN"), require = 1)
    private void questweft$commit(CallbackInfoReturnable<Boolean> ci) {
        if (questweft$tank == null || questweft$chemical == null) return;
        int made = outputSlot.getCount() - questweft$count;
        long amount = questweft$stock - questweft$tank.getStored();
        if (made <= 0 || amount <= 0) return;
        TileEntityChemicalCrystallizer machine = (TileEntityChemicalCrystallizer)(Object)this;
        ItemStack product = outputSlot.getStack().copy();
        product.setCount(made);
        Object token = new Object();
        ChemicalEvents.emit(machine, false, token, questweft$chemical.toString(), amount, ItemStack.EMPTY);
        ResourceEvents.produced(machine, token, null, ItemStack.EMPTY, product);
    }
}
