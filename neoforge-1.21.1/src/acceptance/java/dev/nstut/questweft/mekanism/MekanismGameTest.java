package dev.nstut.questweft.mekanism;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.world.level.block.entity.BlockEntity;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import mekanism.common.content.blocktype.FactoryType;
import mekanism.common.inventory.slot.FactoryInputInventorySlot;
import mekanism.common.registries.MekanismBlocks;
import mekanism.common.registries.MekanismChemicals;
import mekanism.common.tile.TileEntityChemicalTank;
import mekanism.common.tier.FactoryTier;
import mekanism.common.tile.factory.TileEntityFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(QuestweftMekanism.ID)
@PrefixGameTestTemplate(false)
public final class MekanismGameTest {
    private static BlockEntity observed;
    private static final Set<Object> operations = new HashSet<>();
    private static int calls;

    public static void observe(BlockEntity source, String id, Object operation, ResourceLocation recipe,
                               ItemStack input, ItemStack output) {
        if (source != observed) return;
        calls++;
        if (id.equals(FactoryOperation.TASK) && recipe != null && input.is(Items.RAW_IRON)
                && output.is(Items.IRON_INGOT)) operations.add(operation);
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void chemicalStorage(GameTestHelper test) {
        BlockPos pos = new BlockPos(1, 1, 1);
        test.setBlock(pos, MekanismBlocks.BASIC_CHEMICAL_TANK.defaultState());
        TileEntityChemicalTank tank = test.getBlockEntity(pos);
        test.assertTrue(QuestweftMekanism.chemicalStock(tank, "mekanism:hydrogen") == 0, "Empty tank unavailable");
        tank.getChemicalTank().setStack(MekanismChemicals.HYDROGEN.asStack(1234));
        test.assertTrue(QuestweftMekanism.chemicalStock(tank, "mekanism:hydrogen") == 1234, "Wrong hydrogen amount");
        test.assertTrue(QuestweftMekanism.chemicalStock(tank, "mekanism:oxygen") == 0, "Chemical filter ignored");
        test.assertTrue(QuestweftMekanism.chemicalStock(tank, "questweft:missing") == -1, "Unknown ID treated as zero");
        tank.getChemicalTank().setStack(MekanismChemicals.OXYGEN.asStack(10));
        test.assertTrue(QuestweftMekanism.chemicalStock(tank, "mekanism:hydrogen") == 0, "Stale tank reading");
        test.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void parallelSmelting(GameTestHelper test) {
        var id = ResourceLocation.parse("questweft_mekanism:factory_lanes");
        test.assertTrue(TaskTypes.TYPES.containsKey(id), "Missing FTB factory task");
        var fusion = ResourceLocation.parse("questweft_mekanism:fusion_burning");
        test.assertTrue(TaskTypes.TYPES.containsKey(fusion) == ModList.get().isLoaded("mekanismgenerators"),
                "Generators task registration does not match the loaded mods");

        BlockPos pos = new BlockPos(1, 1, 1);
        test.setBlock(pos, MekanismBlocks.getFactory(FactoryTier.BASIC, FactoryType.SMELTING).defaultState());
        TileEntityFactory<?> factory = test.getBlockEntity(pos);
        observed = factory;
        operations.clear();
        calls = 0;
        var energy = factory.getEnergyContainer();
        energy.setEnergy(energy.getMaxEnergy());
        test.assertTrue(QuestweftMekanism.energyStored(factory, "") == energy.getEnergy(), "Wrong initial joules");
        if (factory.isSorting()) factory.toggleSorting();
        factory.getInventorySlots(null).stream().filter(FactoryInputInventorySlot.class::isInstance).limit(2)
                .forEach(slot -> slot.setStack(new ItemStack(Items.RAW_IRON, 1)));

        test.runAfterDelay(10, () -> {
            test.assertTrue(QuestweftMekanism.factoryLanes(factory, "") == 2, "Expected two processing lanes");
            test.assertTrue(QuestweftMekanism.factoryLanes(factory, "minecraft:furnace") == -1, "Block filter ignored");
            test.assertTrue(factory.getLastUsage() > 0, "Running factory consumed no energy");
            energy.setEnergy(0);
        });
        test.runAfterDelay(15, () -> {
            test.assertTrue(QuestweftMekanism.factoryLanes(factory, "") == 0, "Stalled lanes counted");
            test.assertTrue(factory.getLastUsage() == 0, "Power loss did not stop consumption");
            test.assertTrue(calls == 0, "Stalled lanes reported operations");
            energy.setEnergy(energy.getMaxEnergy());
        });
        test.runAfterDelay(15L + factory.getTicksRequired() + 10, () -> {
            int ingots = factory.getInventorySlots(null).stream().filter(slot -> slot.getStack().is(Items.IRON_INGOT))
                    .mapToInt(slot -> slot.getCount()).sum();
            test.assertTrue(ingots == 2, "Expected one ingot per lane");
            test.assertTrue(calls == 2 && operations.size() == 2, "Expected two distinct committed operations");
            observed = null;
            test.succeed();
        });
    }
}
