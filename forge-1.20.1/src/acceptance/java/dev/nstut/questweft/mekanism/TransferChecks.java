package dev.nstut.questweft.mekanism;

import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.task.Task;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import java.util.UUID;
import mekanism.common.content.qio.QIOFrequency;
import mekanism.common.lib.frequency.Frequency.FrequencyIdentity;
import mekanism.common.lib.frequency.FrequencyType;
import mekanism.common.registries.MekanismBlocks;
import mekanism.common.registries.MekanismItems;
import mekanism.common.tile.qio.TileEntityQIODriveArray;
import mekanism.common.tile.qio.TileEntityQIOExporter;
import mekanism.common.tile.qio.TileEntityQIOImporter;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;

final class TransferChecks {
    static void link(MinecraftServer server, UUID team, BlockEntity target) {
        try {
            var type = Class.forName("dev.nstut.questweft.Bindings");
            var of = type.getDeclaredMethod("of", MinecraftServer.class);
            var method = type.getDeclaredMethod(target == null ? "bind" : "add", UUID.class, BlockEntity.class);
            of.setAccessible(true);
            method.setAccessible(true);
            if (!(boolean) method.invoke(of.invoke(null, server), team, target)) throw new AssertionError("Link failed");
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }

    static Task task(Quest quest, long id, String name) {
        return task(quest, id, name, "minecraft:iron_ingot");
    }

    static Task task(Quest quest, long id, String name, String filter) {
        var type = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_mekanism:" + name));
        var task = type.createTask(id, quest);
        var tag = new CompoundTag();
        tag.putLong("count", name.equals("slurry_used") ? 32 : 1000);
        tag.putString("scope", "LINKED");
        tag.putString("output", filter);
        if (name.startsWith("slurry_") || name.equals("pigment_extracted")) {
            tag.putString("recipe", "example:obsolete");
            tag.putString("input", name.equals("pigment_extracted") ? "minecraft:red_dye" : "minecraft:stone");
        }
        task.readData(tag);
        task.onCreated();
        return task;
    }

    private static void staleFilters(GameTestHelper test, Quest quest) {
        var tag = new CompoundTag();
        tag.putString("recipe", "example:obsolete");
        tag.putString("input", "minecraft:red_dye");
        tag.putString("output", "mekanism:red");
        tag.putLong("count", 256);
        // A generic processing task uses the same wire layout and can still write obsolete values.
        var sender = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_mekanism:machine_processing"))
                .createTask(62920, quest);
        sender.readData(tag);
        var preserved = new CompoundTag();
        sender.writeData(preserved);
        test.assertTrue(preserved.getString("recipe").equals("example:obsolete")
                && preserved.getString("input").equals("minecraft:red_dye"), "Valid machine filters lost");
        for (String name : java.util.List.of("chemical_production", "chemical_consumption", "pigment_extracted",
                "slurry_used", "slurry_cleaned", "sps_polonium_consumed", "sps_antimatter_produced",
                "qio_import", "qio_export", "transporter_delivery", "miner_output")) {
            var target = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_mekanism:" + name))
                    .createTask(62921, quest);
            boolean item = switch (name) {
                case "chemical_production", "pigment_extracted", "qio_import", "qio_export", "transporter_delivery" -> true;
                default -> false;
            };
            for (boolean network : new boolean[]{false, true}) {
                if (network) {
                    var packet = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                    try {
                        sender.writeNetData(packet);
                        target.readNetData(packet);
                        test.assertTrue(!packet.isReadable(), "Extra filter packet bytes");
                    } finally {
                        packet.release();
                    }
                } else target.readData(tag);
                var normalized = new CompoundTag();
                target.writeData(normalized);
                test.assertTrue(normalized.getString("recipe").isEmpty()
                        && normalized.getString("input").equals(item ? "minecraft:red_dye" : "")
                        && normalized.getString("output").equals("mekanism:red") && normalized.getLong("count") == 256,
                        "Unsupported filters persisted on " + name + " network=" + network);
            }
        }
        System.out.println("Questweft 11 provider filter rules passed NBT and wire, valid machine filters preserved");
    }

    static void chemicals(GameTestHelper test) {
        var file = ServerQuestFile.INSTANCE;
        var owner = file.getOrCreateTeamData(UUID.randomUUID());
        var rival = file.getOrCreateTeamData(UUID.randomUUID());
        var chapter = new Chapter(62901, file, file.getDefaultChapterGroup());
        chapter.onCreated();
        var quest = new Quest(62902, chapter);
        quest.onCreated();
        staleFilters(test, quest);
        NuclearChecks.run(test, owner, rival, quest);
        EnergyChecks.start(test);
        var clean = task(quest, 62903, "slurry_cleaned", "mekanism:clean_iron");
        var dirty = task(quest, 62904, "slurry_used", "mekanism:dirty_iron");
        var pigment = task(quest, 62905, "pigment_extracted", "mekanism:red");
        var smelted = task(quest, 62908, "machine_processing");
        var ingots = task(quest, 62909, "machine_output");
        var dependent = new Quest(62906, chapter);
        dependent.onCreated();
        dependent.addDependency(dirty);
        var locked = task(dependent, 62907, "slurry_cleaned", "mekanism:clean_iron");
        file.refreshIDMap();
        test.assertTrue(!dependent.areDependenciesComplete(owner), "Slurry dependency not locked");
        var wash = new BlockPos(3, 2, 3);
        var dye = wash.above(2);
        var smelterPos = wash.east(2);
        test.setBlock(smelterPos, MekanismBlocks.ENERGIZED_SMELTER.getBlock().defaultBlockState());
        var smelter = (mekanism.common.tile.prefab.TileEntityElectricMachine) test.getBlockEntity(smelterPos);
        var input = smelter.getInventorySlots(null).stream()
                .filter(mekanism.common.inventory.slot.InputInventorySlot.class::isInstance).findFirst().orElseThrow();
        var output = smelter.getInventorySlots(null).stream()
                .filter(mekanism.common.inventory.slot.OutputInventorySlot.class::isInstance).findFirst().orElseThrow();
        input.setStack(new ItemStack(Items.RAW_IRON));
        link(test.getLevel().getServer(), owner.getTeamId(), smelter);
        test.setBlock(wash, MekanismBlocks.CHEMICAL_WASHER.getBlock().defaultBlockState());
        test.setBlock(dye, MekanismBlocks.PIGMENT_EXTRACTOR.getBlock().defaultBlockState());
        var washer = (mekanism.common.tile.machine.TileEntityChemicalWasher) test.getBlockEntity(wash);
        var extractor = (mekanism.common.tile.machine.TileEntityPigmentExtractor) test.getBlockEntity(dye);
        var server = test.getLevel().getServer();
        link(server, owner.getTeamId(), washer);
        link(server, owner.getTeamId(), extractor);
        var iron = mekanism.api.MekanismAPI.slurryRegistry().getValue(ResourceLocation.parse("mekanism:dirty_iron"));
        washer.inputTank.setStack(new mekanism.api.chemical.slurry.SlurryStack(iron, 32));
        washer.fluidTank.setStack(new net.minecraftforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 160));
        var red = new ItemStack(Items.RED_DYE);
        extractor.getInventorySlots(null).stream()
                .filter(mekanism.common.inventory.slot.InputInventorySlot.class::isInstance)
                .findFirst().orElseThrow().setStack(red);
        test.runAfterDelay(10, () -> {
            test.assertTrue(owner.getProgress(clean) == 0 && owner.getProgress(dirty) == 0
                    && owner.getProgress(pigment) == 0, "Unpowered chemical progress");
            test.assertTrue(input.getCount() == 1 && output.isEmpty() && owner.getProgress(ingots) == 0,
                    "Smelting credited before power");
            var rate = mekanism.api.math.FloatingLong.create(1000);
            test.assertTrue(smelter.insertEnergy(0, rate, null, mekanism.api.Action.EXECUTE).isZero(), "Machine energy insert");
            washer.getEnergyContainer().setEnergy(washer.getEnergyContainer().getMaxEnergy());
            extractor.getEnergyContainer().setEnergy(extractor.getEnergyContainer().getMaxEnergy());
        });
        test.runAfterDelay(11, () -> {
            smelter.insertEnergy(0, mekanism.api.math.FloatingLong.create(1000), null, mekanism.api.Action.EXECUTE);
            MetricChecks.energy(test, "energy_input", smelter, 1000);
            smelter.getEnergyContainer().setEnergy(smelter.getEnergyContainer().getMaxEnergy());
        });
        test.runAfterDelay(300, () -> {
            test.assertTrue(input.isEmpty() && output.getStack().is(Items.IRON_INGOT) && output.getCount() == 1
                    && owner.getProgress(smelted) == 1 && owner.getProgress(ingots) == 1
                    && rival.getProgress(smelted) == 0 && rival.getProgress(ingots) == 0,
                    "Smelting credits " + owner.getProgress(smelted) + "/" + owner.getProgress(ingots));
            System.out.println("Questweft standalone smelter 1 raw iron, 1 operation, 1 ingot, rival 0");
            test.assertTrue(washer.inputTank.isEmpty() && washer.fluidTank.isEmpty() && washer.outputTank.getStored() == 32
                    && owner.getProgress(clean) == 32 && owner.getProgress(dirty) == 32,
                    "Washer stock " + washer.outputTank.getStored() + " credits " + owner.getProgress(clean) + "/" + owner.getProgress(dirty));
            test.assertTrue(extractor.pigmentTank.getStored() == 256 && owner.getProgress(pigment) == 256,
                    "Pigment stock " + extractor.pigmentTank.getStored() + " credits " + owner.getProgress(pigment));
            test.assertTrue(rival.getProgress(clean) == 0 && rival.getProgress(dirty) == 0
                    && rival.getProgress(pigment) == 0, "Chemical progress crossed teams");
            System.out.println("Questweft 32 dirty iron + 160 water -> 32 clean, red dye -> 256 pigment, rival 0");
            test.assertTrue(dependent.areDependenciesComplete(owner) && owner.getProgress(locked) == 0,
                    "Washer unlocked and advanced a dependent task with one operation");
            if (java.nio.file.Files.isRegularFile(java.nio.file.Path.of("config/ftbquests/quests/chapters/weft_iron.snbt"))) {
                var first = file.getTask(0x5D20010000000021L);
                var second = file.getTask(0x5D20010000000022L);
                test.assertTrue(first != null && second != null && owner.getProgress(first) == 32
                        && owner.getProgress(second) == 0 && rival.getProgress(second) == 0,
                        "Imported chapter progress mismatch at operation 1");
                System.out.println("Questweft imported weft_iron progress 32/0, rival 0");
            }
            System.out.println("Questweft final wash unlocked dependent at 0, existing task reached 32");
            washer.inputTank.setStack(new mekanism.api.chemical.slurry.SlurryStack(iron, 1));
            washer.fluidTank.setStack(new net.minecraftforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 5));
        });
        test.runAfterDelay(325, () -> {
            test.assertTrue(washer.outputTank.getStored() == 33 && owner.getProgress(clean) == 33
                    && owner.getProgress(locked) == 1 && rival.getProgress(locked) == 0,
                    "Next wash did not credit both open tasks");
            if (java.nio.file.Files.isRegularFile(java.nio.file.Path.of("config/ftbquests/quests/chapters/weft_iron.snbt"))) {
                var first = file.getTask(0x5D20010000000021L);
                var second = file.getTask(0x5D20010000000022L);
                test.assertTrue(first != null && second != null && owner.getProgress(first) == 32
                        && owner.getProgress(second) == 1 && rival.getProgress(second) == 0,
                        "Imported chapter progress mismatch at operation 2");
                System.out.println("Questweft imported weft_iron progress 32/1, rival 0");
            }
            System.out.println("Questweft next wash advanced dependent to 1, existing to 33, rival 0");
            link(server, owner.getTeamId(), null);
            locked.deleteSelf();
            dependent.deleteSelf();
            ingots.deleteSelf();
            smelted.deleteSelf();
            clean.deleteSelf();
            dirty.deleteSelf();
            pigment.deleteSelf();
            quest.deleteSelf();
            chapter.deleteSelf();
            file.refreshIDMap();
        });
    }

    static void start(GameTestHelper test) {
        var file = ServerQuestFile.INSTANCE;
        var owner = file.getOrCreateTeamData(UUID.randomUUID());
        var rival = file.getOrCreateTeamData(UUID.randomUUID());
        var chapter = new Chapter(62711, file, file.getDefaultChapterGroup());
        chapter.onCreated();
        var quest = new Quest(62712, chapter);
        quest.onCreated();
        var imports = task(quest, 62713, "qio_import");
        var exports = task(quest, 62714, "qio_export");
        var delivered = task(quest, 62715, "transporter_delivery");
        var mined = task(quest, 62716, "miner_output", "minecraft:gold_block");
        file.refreshIDMap();
        var drive = (TileEntityQIODriveArray) test.getBlockEntity(new BlockPos(0, 1, 1));
        var key = new FrequencyIdentity("QuestweftTransfers", false);
        var team = owner.getTeamId();
        drive.setFrequency(FrequencyType.QIO, key, team);
        drive.getDriveSlots().get(0).setStack(new ItemStack(MekanismItems.BASE_QIO_DRIVE.asItem()));
        QIOFrequency stock = drive.getQIOFrequency();
        var a = new BlockPos(1, 1, 1);
        var b = new BlockPos(3, 1, 1);
        test.setBlock(a, MekanismBlocks.QIO_IMPORTER.getBlock().defaultBlockState());
        test.setBlock(b, MekanismBlocks.QIO_EXPORTER.getBlock().defaultBlockState());
        var importer = (TileEntityQIOImporter) test.getBlockEntity(a);
        var exporter = (TileEntityQIOExporter) test.getBlockEntity(b);
        var server = test.getLevel().getServer();
        link(server, team, importer);
        link(server, team, exporter);
        var input = a.relative(importer.getDirection().getOpposite());
        var output = b.relative(exporter.getDirection().getOpposite());
        test.setBlock(input, Blocks.BARREL);
        test.setBlock(output, Blocks.BARREL);
        var from = (BarrelBlockEntity) test.getBlockEntity(input);
        var to = (BarrelBlockEntity) test.getBlockEntity(output);
        from.setItem(0, new ItemStack(Items.IRON_INGOT, 12));
        for (int i = 0; i < to.getContainerSize(); i++) to.setItem(i, new ItemStack(Items.STONE, 64));
        if (!importer.getImportWithoutFilter()) importer.toggleImportWithoutFilter();
        if (!exporter.getExportWithoutFilter()) exporter.toggleExportWithoutFilter();
        importer.setFrequency(FrequencyType.QIO, key, team);
        exporter.setFrequency(FrequencyType.QIO, key, team);
        // Native search, block replacement and inventory insertion, without calling the output hook.
        var drill = new BlockPos(1, 5, 1);
        var vein = drill.below(2);
        test.setBlock(vein, Blocks.GOLD_BLOCK);
        test.setBlock(drill, MekanismBlocks.DIGITAL_MINER.getBlock().defaultBlockState());
        var miner = (mekanism.common.tile.machine.TileEntityDigitalMiner) test.getBlockEntity(drill);
        link(server, team, miner);
        int height = test.absolutePos(vein).getY();
        miner.setRadiusFromPacket(1);
        miner.setMinYFromPacket(height);
        miner.setMaxYFromPacket(height);
        miner.getFilterManager().addFilter(new mekanism.common.content.miner.MinerItemStackFilter(new ItemStack(Items.GOLD_BLOCK)));
        miner.start();
        // A separate north row exercises the real transporter tick and final insertion.
        var source = new BlockPos(0, 2, 0);
        var sink = source.east(3);
        test.setBlock(source, Blocks.BARREL);
        test.setBlock(sink, Blocks.BARREL);
        var origin = (BarrelBlockEntity) test.getBlockEntity(source);
        var destination = (BarrelBlockEntity) test.getBlockEntity(sink);
        origin.setItem(0, new ItemStack(Items.IRON_INGOT, 5));
        for (int i = 0; i < destination.getContainerSize(); i++) destination.setItem(i, new ItemStack(Items.STONE, 64));
        for (var pos : new BlockPos[]{source.east(), sink.west()}) {
            test.setBlock(pos, MekanismBlocks.ULTIMATE_LOGISTICAL_TRANSPORTER.getBlock().defaultBlockState());
            link(server, team, test.getBlockEntity(pos));
        }
        test.runAfterDelay(10, () -> {
            var tile = (mekanism.common.tile.transmitter.TileEntityTransmitter) test.getBlockEntity(source.east());
            var west = net.minecraft.core.Direction.WEST;
            tile.getTransmitter().setConnectionTypeRaw(west, mekanism.common.lib.transmitter.ConnectionType.PULL);
            tile.getTransmitter().onModeChange(west);
        });
        test.runAfterDelay(60, () -> {
            test.assertTrue(owner.getProgress(delivered) == 0, "Blocked transporter credited");
            test.assertTrue(test.getBlockState(vein).is(Blocks.GOLD_BLOCK) && owner.getProgress(mined) == 0,
                    "Unpowered miner credited");
            miner.getEnergyContainer().setEnergy(miner.getEnergyContainer().getMaxEnergy());
            destination.setItem(0, ItemStack.EMPTY);
            test.assertTrue(from.isEmpty() && stock.getTotalItemCount() == 12 && owner.getProgress(imports) == 12
                    && owner.getProgress(exports) == 0, "Blocked QIO balance " + stock.getTotalItemCount() + " credits "
                    + owner.getProgress(imports) + "/" + owner.getProgress(exports));
            to.setItem(0, ItemStack.EMPTY);
        });
        test.runAfterDelay(210, () -> {
            long drops = miner.getInventorySlots(null).stream().filter(s -> s.getStack().is(Items.GOLD_BLOCK))
                    .mapToLong(s -> s.getCount()).sum();
            test.assertTrue(test.getBlockState(vein).isAir() && drops == 1 && owner.getProgress(mined) == 1
                    && rival.getProgress(mined) == 0, "Miner block=" + test.getBlockState(vein)
                    + " drops=" + drops + " owner=" + owner.getProgress(mined) + " queued=" + miner.getToMine());
            System.out.println("Questweft miner unpowered 0, one gold block removed, drops 1 owner 1 rival 0");
            miner.stop();
            mined.deleteSelf();
            test.assertTrue(stock.getTotalItemCount() == 0 && to.getItem(0).is(Items.IRON_INGOT)
                    && to.getItem(0).getCount() == 12 && owner.getProgress(exports) == 12
                    && owner.getProgress(imports) == 12 && rival.getProgress(exports) == 0 && rival.getProgress(imports) == 0,
                    "Incorrect QIO export " + stock.getTotalItemCount() + " credits " + owner.getProgress(exports));
            System.out.println("Questweft QIO 12 iron imported, blocked export 0, retry 12, rival 0");
            test.assertTrue(origin.isEmpty() && destination.getItem(0).is(Items.IRON_INGOT)
                    && destination.getItem(0).getCount() == 5 && owner.getProgress(delivered) == 5
                    && rival.getProgress(delivered) == 0, "Transporter final items " + destination.getItem(0)
                    + " credit " + owner.getProgress(delivered));
            System.out.println("Questweft two transporters blocked 0, delivered 5 iron, owner 5 rival 0");
            delivered.deleteSelf();
            drive.removeFrequency(FrequencyType.QIO, key, team);
            imports.deleteSelf();
            exports.deleteSelf();
            var sequence = new Quest(62717, chapter);
            sequence.onCreated();
            var first = task(quest, 62718, "miner_output", "");
            var count = new CompoundTag();
            first.writeData(count);
            count.putLong("count", 1);
            first.readData(count);
            sequence.addDependency(first);
            var next = task(sequence, 62719, "miner_output", "");
            var open = task(quest, 62720, "miner_output", "");
            var flower = task(quest, 62721, "miner_output", "minecraft:dandelion");
            file.refreshIDMap();
            var slots = miner.getInventorySlots(null).stream()
                    .filter(slot -> !(slot instanceof mekanism.common.inventory.slot.EnergyInventorySlot)).toList();
            test.assertTrue(slots.size() == 27, "Expected 27 main miner slots");
            miner.getFilterManager().addFilter(new mekanism.common.content.miner.MinerTagFilter("minecraft:flower_pots"));
            Runnable startPot = () -> {
                miner.reset();
                test.setBlock(vein.below(), Blocks.STONE);
                test.setBlock(vein, Blocks.POTTED_DANDELION);
                miner.getEnergyContainer().setEnergy(miner.getEnergyContainer().getMaxEnergy());
                miner.start();
            };
            startPot.run();
            // A full native buffer falls short of the next mining interval at this cost.
            for (int tick = 25; tick < 300; tick += 25) {
                test.runAfterDelay(tick, () -> miner.getEnergyContainer().setEnergy(miner.getEnergyContainer().getMaxEnergy()));
            }
            test.runAfterDelay(150, () -> {
                test.assertTrue(miner.getToMine() == 0 && test.getBlockState(vein).isAir()
                        && owner.getProgress(first) == 1 && owner.getProgress(next) == 0
                        && owner.getProgress(open) == 2 && owner.getProgress(flower) == 1,
                        "First pot must not advance newly available task. Open=" + owner.getProgress(open)
                                + " next=" + owner.getProgress(next) + " pending=" + miner.getToMine()
                                + " block=" + test.getBlockState(vein) + " energy=" + miner.getEnergyContainer().getEnergy());
                System.out.println("MINER_BATCH first open=2 dependent=0 filtered=1");
                startPot.run();
            });
            test.runAfterDelay(300, () -> {
                long flowers = slots.stream().filter(slot -> slot.getStack().is(Items.DANDELION)).mapToLong(s -> s.getCount()).sum();
                long pots = slots.stream().filter(slot -> slot.getStack().is(Items.FLOWER_POT)).mapToLong(s -> s.getCount()).sum();
                test.assertTrue(miner.getToMine() == 0 && flowers == 2 && pots == 2 && owner.getProgress(first) == 1
                        && owner.getProgress(next) == 2 && owner.getProgress(open) == 4 && owner.getProgress(flower) == 2
                        && rival.getProgress(open) == 0, "Miner batch count mismatch");
                System.out.println("MINER_BATCH flowers=2 pots=2 open=4 dependent=2 filtered=2 pending=0 rival=0");
                miner.stop();
                // tryMineBlock preflights space. Exercise add's partial-insertion branch directly.
                slots.forEach(slot -> slot.setStack(new ItemStack(Items.STONE, 64)));
                slots.get(0).setStack(new ItemStack(Items.DANDELION, 63));
                try {
                    var add = miner.getClass().getDeclaredMethod("add", java.util.List.class);
                    add.setAccessible(true);
                    add.invoke(miner, java.util.List.of(new ItemStack(Items.DANDELION, 4), new ItemStack(Items.FLOWER_POT)));
                } catch (ReflectiveOperationException failure) {
                    throw new AssertionError(failure);
                }
                test.assertTrue(slots.get(0).getCount() == 64 && owner.getProgress(open) == 5
                        && owner.getProgress(flower) == 3 && owner.getProgress(next) == 3,
                        "Partial miner add overcounted");
                slots.get(1).setStack(ItemStack.EMPTY);
                slots.get(2).setStack(ItemStack.EMPTY);
            });
            test.runAfterDelay(340, () -> {
                test.assertTrue(owner.getProgress(open) == 5 && owner.getProgress(next) == 3
                        && rival.getProgress(open) == 0, "Overflow retry double count");
                System.out.println("MINER_BATCH partial offered=5 accepted=1 retry credit=0");
                link(server, team, null);
                next.deleteSelf();
                sequence.deleteSelf();
                first.deleteSelf();
                open.deleteSelf();
                flower.deleteSelf();
                quest.deleteSelf();
                chapter.deleteSelf();
                file.refreshIDMap();
                test.succeed();
            });
        });
    }
}
