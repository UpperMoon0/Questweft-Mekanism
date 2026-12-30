package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.api.Processing;
import dev.nstut.questweft.api.ResourceEvents;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.tile.base.TileEntityMekanism;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** A cache belongs to a single lane. Measure actual reagent debits separately from final item conversion. */
public final class HybridOperation {
    public interface Listener {
        void questweft$attach(HybridOperation operation);
    }

    private final TileEntityMekanism machine;
    private final String task;
    private final ResourceLocation recipe;
    private final IInventorySlot input;
    private final IInventorySlot output;
    private final IInventorySlot secondary;
    private final mekanism.api.chemical.IChemicalTank tank;
    private final ResourceLocation debit;
    private mekanism.api.chemical.Chemical chemical;
    private long stock;
    private int extra;
    private ItemStack original = ItemStack.EMPTY;
    private int previous, operations;

    public HybridOperation(TileEntityMekanism machine, boolean factory, Object recipe, IInventorySlot input, IInventorySlot output) {
        this(machine, factory, recipe, input, output, null);
    }

    public HybridOperation(TileEntityMekanism machine, boolean factory, Object recipe, IInventorySlot input,
                           IInventorySlot output, IInventorySlot secondary) {
        if (machine instanceof mekanism.common.tile.machine.TileEntityMetallurgicInfuser infuser) {
            tank = infuser.infusionTank;
            debit = ChemicalEvents.INFUSE;
        } else if (machine instanceof mekanism.common.tile.machine.TileEntityPaintingMachine painter) {
            tank = painter.pigmentTank;
            debit = ChemicalEvents.PAINT;
        } else if (machine instanceof mekanism.common.tile.prefab.TileEntityAdvancedElectricMachine advanced) {
            tank = advanced.chemicalTank;
            debit = ChemicalEvents.GAS;
        } else if (machine instanceof mekanism.common.tile.factory.TileEntityItemStackChemicalToItemStackFactory line) {
            tank = line.getChemicalTank();
            debit = line.getRecipeType() == mekanism.common.recipe.MekanismRecipeType.METALLURGIC_INFUSING
                    ? ChemicalEvents.INFUSE : ChemicalEvents.GAS;
        } else {
            tank = null;
            debit = null;
        }
        this.secondary = secondary;
        this.machine = machine;
        this.task = factory ? FactoryOperation.TASK : FactoryOperation.MACHINE_TASK;
        this.recipe = identify(machine, recipe);
        this.input = input;
        this.output = output;
    }

    private static ResourceLocation identify(TileEntityMekanism machine, Object recipe) {
        if (machine instanceof mekanism.common.recipe.lookup.IRecipeLookupHandler<?> lookup) {
            for (var entry : lookup.getRecipeType().getRecipes(machine.getLevel())) {
                if (entry.value() == recipe) return entry.id();
            }
        }
        return null;
    }

    public void beforeDebit() {
        if (tank == null) return;
        stock = tank.getStored();
        chemical = tank.isEmpty() ? null : tank.getStack().getChemical();
    }

    private long consumed() {
        if (chemical == null || !tank.isEmpty() && tank.getStack().getChemical() != chemical) return 0;
        return stock - tank.getStored();
    }

    public void afterDebit(Object lane) {
        long spent = consumed();
        if (spent > 0 && recipe != null && !input.isEmpty())
            ChemicalEvents.commit(machine, debit, FactoryOperation.token(machine, lane), chemical, spent, input.getStack());
    }

    public void before(int count) {
        beforeDebit();
        original = input.getStack().copy();
        previous = output.getCount();
        if (secondary != null) extra = secondary.getCount();
        operations = count;
    }

    public void after(Object lane) {
        ItemStack consumed = original;
        original = ItemStack.EMPTY;
        int used = consumed.getCount() - input.getCount();
        int made = output.getCount() - previous;
        if (recipe == null || operations <= 0 || used <= 0 || made <= 0 ||
                used % operations != 0 || made % operations != 0) return;
        if (secondary != null) {
            int usedExtra = extra - secondary.getCount();
            if (usedExtra <= 0 || usedExtra % operations != 0) return;
        }
        ItemStack product = output.getStack().copy();
        consumed.setCount(used / operations);
        product.setCount(made / operations);
        long spent = consumed();
        for (int i = 0; i < operations; i++) {
            Object token = i == 0 ? FactoryOperation.token(machine, lane) : new Object();
            if (chemical != null && spent > 0 && spent % operations == 0)
                ChemicalEvents.commit(machine, debit, token, chemical, spent / operations, consumed);
            Processing.record(machine, task, token, recipe, consumed, product);
            ResourceEvents.produced(machine, token, recipe, consumed, product);
        }
    }
}
