package dev.nstut.questweft.mekanism.mixin;

import dev.nstut.questweft.mekanism.ChemicalEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import net.minecraft.world.item.ItemStack;
import dev.nstut.questweft.api.ResourceEvents;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.chemical.merged.MergedChemicalTank;
import mekanism.common.tile.machine.TileEntityChemicalCrystallizer;
import mekanism.common.inventory.slot.OutputInventorySlot;

@Mixin(value = TileEntityChemicalCrystallizer.class, remap = false)
abstract class Crystallization {
    @Shadow private OutputInventorySlot outputSlot;
    @Unique private MergedChemicalTank.Current questweft$registry;
    @Unique private long questweft$stock;
    @Unique private int questweft$count;
    @Unique private IChemicalTank<?, ?> questweft$tank;
    @Unique private net.minecraft.resources.ResourceLocation questweft$chemical;

    @Inject(method = "onUpdateServer()V", at = @At(value = "INVOKE",
            target = "Lmekanism/common/recipe/lookup/monitor/RecipeCacheLookupMonitor;updateAndProcess()Z"), require = 1)
    private void questweft$before(CallbackInfo ci) {
        TileEntityChemicalCrystallizer machine = (TileEntityChemicalCrystallizer)(Object)this;
        MergedChemicalTank.Current current = machine.inputTank.getCurrent();
        if (current == MergedChemicalTank.Current.EMPTY) {
            questweft$tank = null;
            return;
        }
        IChemicalTank<?, ?> tank = machine.inputTank.getTankFromCurrent(current);
        questweft$registry = current;
        questweft$tank = tank;
        questweft$stock = tank.getStored();
        questweft$chemical = tank.isEmpty() ? null : tank.getType().getRegistryName();
        questweft$count = outputSlot.getCount();
    }

    @Inject(method = "onUpdateServer()V", at = @At("RETURN"), require = 1)
    private void questweft$commit(CallbackInfo ci) {
        if (questweft$tank == null || questweft$chemical == null) return;
        int made = outputSlot.getCount() - questweft$count;
        long amount = questweft$stock - questweft$tank.getStored();
        if (made <= 0 || amount <= 0) return;
        TileEntityChemicalCrystallizer machine = (TileEntityChemicalCrystallizer)(Object)this;
        ItemStack product = outputSlot.getStack().copy();
        product.setCount(made);
        Object token = new Object();
        int matches = (MekanismAPI.gasRegistry().containsKey(questweft$chemical) ? 1 : 0)
                + (MekanismAPI.infuseTypeRegistry().containsKey(questweft$chemical) ? 1 : 0)
                + (MekanismAPI.pigmentRegistry().containsKey(questweft$chemical) ? 1 : 0)
                + (MekanismAPI.slurryRegistry().containsKey(questweft$chemical) ? 1 : 0);
        String name = questweft$chemical.toString();
        if (matches > 1) name = questweft$registry.name().toLowerCase(java.util.Locale.ROOT) + "/" + name;
        ChemicalEvents.emit(machine, false, token, name, amount, ItemStack.EMPTY);
        ResourceEvents.produced(machine, token, null, ItemStack.EMPTY, product);
    }
}
