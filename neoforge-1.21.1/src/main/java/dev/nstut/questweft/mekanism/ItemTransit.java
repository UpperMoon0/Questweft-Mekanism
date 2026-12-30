package dev.nstut.questweft.mekanism;

import dev.nstut.questweft.api.Processing;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Count items at distinct transfer boundaries, never manufacturing. */
public final class ItemTransit {
    public static final ResourceLocation MINED = ResourceLocation.parse("questweft_mekanism:miner_output");
    public static final ResourceLocation IMPORT = ResourceLocation.parse("questweft_mekanism:qio_import");
    public static final ResourceLocation EXPORT = ResourceLocation.parse("questweft_mekanism:qio_export");
    public static final ResourceLocation DELIVERY = ResourceLocation.parse("questweft_mekanism:transporter_delivery");

    private ItemTransit() {}

    static void register() {
        Processing.registerOutput(MINED.toString(), "minecraft:item/diamond_pickaxe", false);
        Processing.registerOutput(IMPORT.toString(), "minecraft:item/hopper", false);
        Processing.registerOutput(EXPORT.toString(), "minecraft:item/chest_minecart", false);
        Processing.registerOutput(DELIVERY.toString(), "minecraft:item/minecart", false);
    }

    public static void accepted(BlockEntity source, ResourceLocation task, ItemStack moved) {
        if (!moved.isEmpty()) {
            // Each committed slot or type transfer is independent, even within one tick.
            Processing.recordQuantity(source, task.toString(), new Object(), moved, moved.getCount());
        }
    }
}
