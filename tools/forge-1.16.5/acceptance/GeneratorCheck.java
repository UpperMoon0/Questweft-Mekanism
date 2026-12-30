package dev.nstut.questweft;

import dev.nstut.questweft.api.Metrics;
import dev.ftb.mods.ftbquests.quest.*;
import dev.ftb.mods.ftbquests.quest.task.TaskType;
import net.minecraft.nbt.CompoundNBT;
import mekanism.api.math.FloatingLong;
import mekanism.common.registries.MekanismBlocks;
import mekanism.common.registries.MekanismGases;
import mekanism.common.util.ChemicalUtil;
import mekanism.generators.common.config.MekanismGeneratorsConfig;
import mekanism.generators.common.registries.GeneratorsBlocks;
import mekanism.generators.common.registries.GeneratorsGases;
import mekanism.generators.common.registries.GeneratorsItems;
import mekanism.generators.common.tile.fission.TileEntityFissionReactorCasing;
import mekanism.generators.common.tile.fusion.TileEntityFusionReactorController;
import mekanism.generators.common.tile.turbine.TileEntityTurbineCasing;
import mekanism.generators.common.tile.turbine.TileEntityTurbineRotor;
import net.minecraft.block.Blocks;
import net.minecraft.fluid.Fluids;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.fluids.FluidStack;

/** Everything inside the generator-only fixture stays out of the optional-mod-absent class path. */
final class GeneratorCheck {
    private static final BlockPos FUSION = new BlockPos(2, 125, 2), FISSION = FUSION.south(7), TURBINE = FUSION.east(7);
    private static TileEntityFusionReactorController fusion;
    private static TileEntityFissionReactorCasing fission;
    private static TileEntityTurbineCasing turbine;

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static Object identity(String metric, TileEntity tile) {
        return Metrics.identity(new ResourceLocation("questweft_mekanism", metric), tile);
    }

    private static void build(ServerWorld w) {
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(4, 6, 4))) {
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            boolean side = x % 4 == 0 || z % 4 == 0;
            boolean center = x == 2 && z == 2;
            if (y <= 4 && (side || y % 4 == 0)) {
                w.setBlockAndUpdate(FISSION.offset(pos), GeneratorsBlocks.FISSION_REACTOR_CASING.getBlock().defaultBlockState());
                if (!(x % 4 == 0 && z % 4 == 0 && y % 4 == 0))
                    w.setBlockAndUpdate(FUSION.offset(pos), (center && y == 4 ? GeneratorsBlocks.FUSION_REACTOR_CONTROLLER
                            : GeneratorsBlocks.FUSION_REACTOR_FRAME).getBlock().defaultBlockState());
            } else if (center && y < 4) {
                w.setBlockAndUpdate(FISSION.offset(pos), (y == 3 ? GeneratorsBlocks.CONTROL_ROD_ASSEMBLY
                        : GeneratorsBlocks.FISSION_FUEL_ASSEMBLY).getBlock().defaultBlockState());
            }
            BlockPos p = TURBINE.offset(pos);
            if (side || y % 6 == 0)
                w.setBlockAndUpdate(p, (center && y == 6 ? GeneratorsBlocks.TURBINE_VENT
                        : GeneratorsBlocks.TURBINE_CASING).getBlock().defaultBlockState());
            else if (y == 4)
                w.setBlockAndUpdate(p, (center ? GeneratorsBlocks.ROTATIONAL_COMPLEX
                        : MekanismBlocks.PRESSURE_DISPERSER).getBlock().defaultBlockState());
            else if (y == 5)
                w.setBlockAndUpdate(p, (center ? GeneratorsBlocks.ELECTROMAGNETIC_COIL
                        : GeneratorsBlocks.SATURATING_CONDENSER).getBlock().defaultBlockState());
            else if (center) {
                w.setBlockAndUpdate(p, GeneratorsBlocks.TURBINE_ROTOR.getBlock().defaultBlockState());
                TileEntityTurbineRotor rotor = (TileEntityTurbineRotor) w.getBlockEntity(p);
                check(rotor.addBlade(false) && rotor.addBlade(false), "blades");
            }
        }
        fusion = (TileEntityFusionReactorController)w.getBlockEntity(FUSION.offset(2,4,2));
        fission = (TileEntityFissionReactorCasing)w.getBlockEntity(FISSION);
        turbine = (TileEntityTurbineCasing)w.getBlockEntity(TURBINE);
    }

    private static final String[] KEYS = {"fusion_burning", "fission_fuel", "fission_waste", "fission_water",
            "turbine_steam", "turbine_production", "fusion_formed", "fission_formed", "turbine_formed", "fission_heated"};
    private static final MeasurementTask[] readings = new MeasurementTask[KEYS.length];

    private static void register(ServerWorld w, TeamData owner) {
        Bindings links = Bindings.of(w.getServer());
        for (TileEntity tile : new TileEntity[]{fusion, fission, turbine, w.getBlockEntity(TURBINE.east())})
            check(links.add(owner.uuid, tile), "link generator");
        ServerQuestFile f = ServerQuestFile.INSTANCE;
        Quest quest = f.getTask(0x762003).quest;
        for (int i=0; i<KEYS.length; i++) {
            MeasurementTask task = (MeasurementTask)TaskType.createTask(quest,"questweft_mekanism:" + KEYS[i]);
            task.id = 0x762100 + i;
            CompoundNBT tag = new CompoundNBT();
            tag.putLong("threshold", 500000);
            tag.putString("scope","LINKED");
            task.readData(tag);
            task.onCreated();
            readings[i] = task;
        }
        f.refreshIDMap();
        f.save();
    }

    private static void assertValues(ServerWorld w, int tick, TeamData owner, TeamData rival) {
        long[] expected = tick == 200 ? new long[KEYS.length] : new long[]{
                fusion.getMultiblock().isBurning() ? 1 : 0, fission.getMultiblock().fuelTank.getStored(),
                fission.getMultiblock().wasteTank.getStored(), fission.getMultiblock().fluidCoolantTank.getFluidAmount(),
                turbine.getMultiblock().gasTank.getStored(), turbine.getMultiblock().getProductionRate().longValue(),
                1,1,1,fission.getMultiblock().heatedCoolantTank.getStored()};
        for (int i=0; i<KEYS.length; i++) {
            MeasurementTask task = readings[i];
            task.measure(owner,w.getServer());
            task.measure(rival,w.getServer());
            check(owner.getProgress(task)==expected[i] && rival.getProgress(task)==0,
                    KEYS[i]+" expected "+expected[i]+" read "+owner.getProgress(task));
        }
        System.out.println("Q16_MONITOR tick="+tick+" owner="+java.util.Arrays.toString(expected)+" rival=0");
    }

    static void tick(ServerWorld w, int tick, TeamData owner, TeamData rival) {
        if (tick == 45) build(w);
        if (tick < 100) return;
        if (tick == 100) register(w, owner);
        if (tick == 101 || tick == 105 || tick == 130 || tick == 200 || tick == 280)
            assertValues(w, tick, owner, rival);
        if (tick == 100 || tick == 280) {
            System.out.println("Q16_FRAME tick=" + tick + " fusion=" + fusion.getMultiblock().isFormed()
                    + " fission=" + fission.getMultiblock().isFormed() + " turbine=" + turbine.getMultiblock().isFormed());
            check(fusion.getMultiblock().isFormed() && identity("fusion_water", fusion) == fusion.getMultiblock(), "fusion");
            check(fission.getMultiblock().isFormed() && identity("fission_heated", fission) == fission.getMultiblock(), "fission");
            check(turbine.getMultiblock().isFormed() && identity("turbine_production", turbine) == turbine.getMultiblock(), "turbine");
        }
        if (tick == 100) {
            check(!fusion.getMultiblock().isBurning() && !fission.getMultiblock().isBurning()
                    && turbine.getMultiblock().energyContainer.isEmpty(), "premature energy");
            ItemStack charge = ChemicalUtil.getFilledVariant(new ItemStack(GeneratorsItems.HOHLRAUM.get()),
                    MekanismGeneratorsConfig.generators.hohlraumMaxGas.get(), GeneratorsGases.FUSION_FUEL);
            fusion.getMultiblock().getInventorySlots(null).get(0).setStack(charge);
            fusion.getMultiblock().addTemperatureFromEnergyInput(FloatingLong.create(2_000_000_000L));
            fission.getMultiblock().fluidCoolantTank.setStack(new FluidStack(Fluids.WATER, 10000));
            fission.getMultiblock().fuelTank.setStack(MekanismGases.FISSILE_FUEL.getStack(5));
            fission.getMultiblock().setRateLimit(1);
            fission.getMultiblock().setActive(true);
            turbine.getMultiblock().gasTank.setStack(MekanismGases.STEAM.getStack(10000));
        }
        if (tick == 101 || tick == 105 || tick == 130) {
            System.out.println("Q16_REACTION tick=" + tick + " fusion=" + fusion.getMultiblock().isBurning()
                    + " fuel=" + fission.getMultiblock().fuelTank.getStored() + " waste=" + fission.getMultiblock().wasteTank.getStored()
                    + " steam=" + turbine.getMultiblock().gasTank.getStored() + " J=" + turbine.getMultiblock().energyContainer.getEnergy()
                    + " J/t=" + turbine.getMultiblock().getProductionRate());
            if (tick == 101) {
                check(fusion.getMultiblock().isBurning() && fusion.getMultiblock().getInventorySlots(null).get(0).isEmpty(), "ignition");
                check(fission.getMultiblock().isBurning() && fission.getMultiblock().lastBurnRate == 1, "fission burn");
            }
        }
        if (tick == 130) {
            check(!fusion.getMultiblock().isBurning() && fusion.getMultiblock().fuelTank.isEmpty(), "fusion depletion");
            check(!fission.getMultiblock().isBurning() && fission.getMultiblock().wasteTank.getStored() == 5, "waste");
            check(!turbine.getMultiblock().energyContainer.isEmpty() && turbine.getMultiblock().gasTank.getStored() < 10000, "steam");
            fission.getMultiblock().setActive(false);
            for (BlockPos base : new BlockPos[]{FUSION, FISSION, TURBINE}) w.removeBlock(base.offset(2,0,2), false);
        }
        if (tick == 280) {
            fission.getMultiblock().fluidCoolantTank.setStack(new FluidStack(Fluids.WATER, 200000));
            fission.getMultiblock().fuelTank.setStack(MekanismGases.FISSILE_FUEL.getStack(160));
            fission.getMultiblock().setRateLimit(1);
            fission.getMultiblock().setActive(true);
        }
        if (tick >= 281 && tick <= 510) {
            int consumed = Math.min(160, tick-280-Math.min(40,Math.max(0,tick-360)));
            check(fission.getMultiblock().wasteTank.getStored()==5+consumed
                    && fission.getMultiblock().fuelTank.getStored()==160-consumed,"fission balance "+tick);
            if (tick==360) fission.getMultiblock().setActive(false);
            if (tick==400) fission.getMultiblock().setActive(true);
            if (tick%40==0 || tick==510) assertValues(w,tick,owner,rival);
            if (tick==510) {
                check(!fission.getMultiblock().isBurning() && fission.getMultiblock().heatedCoolantTank.getStored()>0
                        && fission.getMultiblock().fluidCoolantTank.getFluidAmount()<200000,"depletion and cooling");
                System.out.println("Q16_COOL depletion=160 waste=165 pause=40 heated="+fission.getMultiblock().heatedCoolantTank.getStored());
                fission.getMultiblock().setActive(false);
            }
        }
        if (tick == 200) {
            check(identity("fusion_water", fusion) == null && identity("fission_heated", fission) == null
                    && identity("turbine_production", turbine) == null, "broken frame still counted");
            System.out.println("Q16_BROKEN unavailable=3");
            w.setBlockAndUpdate(FUSION.offset(2,0,2), GeneratorsBlocks.FUSION_REACTOR_FRAME.getBlock().defaultBlockState());
            w.setBlockAndUpdate(FISSION.offset(2,0,2), GeneratorsBlocks.FISSION_REACTOR_CASING.getBlock().defaultBlockState());
            w.setBlockAndUpdate(TURBINE.offset(2,0,2), GeneratorsBlocks.TURBINE_CASING.getBlock().defaultBlockState());
        }
    }
}
