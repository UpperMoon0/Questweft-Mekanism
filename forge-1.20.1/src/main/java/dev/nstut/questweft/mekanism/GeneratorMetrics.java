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
