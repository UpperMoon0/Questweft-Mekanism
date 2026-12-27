package dev.nstut.questweft.mekanism;

import mekanism.generators.common.content.fission.FissionReactorMultiblockData;
import mekanism.generators.common.content.fusion.FusionReactorMultiblockData;
import mekanism.generators.common.content.turbine.TurbineMultiblockData;

import static dev.nstut.questweft.mekanism.QuestweftMekanism.flag;
import static dev.nstut.questweft.mekanism.QuestweftMekanism.structure;

/** Load only when Mekanism Generators is present. */
final class GeneratorMetrics {
    private GeneratorMetrics() {}

    static void registerAll() {
        structure("fusion_plasma", "minecraft:item/blaze_powder", FusionReactorMultiblockData.class,
                reactor -> Measurements.whole(reactor.getPlasmaTemp()));
        structure("fusion_case", "minecraft:item/blaze_powder", FusionReactorMultiblockData.class,
                reactor -> Measurements.whole(reactor.getCaseTemp()));
        structure("fusion_fuel", "minecraft:item/blaze_powder", FusionReactorMultiblockData.class,
                reactor -> reactor.fuelTank.getStored());
        structure("fission_fuel", "minecraft:item/blaze_rod", FissionReactorMultiblockData.class,
                reactor -> reactor.fuelTank.getStored());
        structure("fission_waste", "minecraft:item/slime_ball", FissionReactorMultiblockData.class,
                reactor -> reactor.wasteTank.getStored());
        structure("fission_damage", "minecraft:item/iron_bars", FissionReactorMultiblockData.class,
                FissionReactorMultiblockData::getDamagePercent);
        structure("fission_burn_rate", "minecraft:item/blaze_rod", FissionReactorMultiblockData.class,
                reactor -> Measurements.whole(reactor.lastBurnRate * 1_000));
        structure("fusion_burning", "minecraft:item/blaze_powder", FusionReactorMultiblockData.class,
                reactor -> flag(reactor.isBurning()));
        structure("fission_burning", "minecraft:item/blaze_rod", FissionReactorMultiblockData.class,
                reactor -> flag(reactor.isBurning()));
        structure("fission_boil", "minecraft:item/water_bucket", FissionReactorMultiblockData.class,
                reactor -> reactor.lastBoilRate);
        structure("turbine_flow", "minecraft:item/feather", TurbineMultiblockData.class,
                turbine -> turbine.clientFlow);
    }
}
