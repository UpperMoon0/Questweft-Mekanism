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
        structure("fusion_deuterium", "minecraft:item/blaze_powder", FusionReactorMultiblockData.class,
                r -> r.deuteriumTank.getStored());
        structure("fusion_tritium", "minecraft:item/blaze_powder", FusionReactorMultiblockData.class,
                r -> r.tritiumTank.getStored());
        structure("fusion_water", "minecraft:item/blaze_powder", FusionReactorMultiblockData.class,
                r -> r.waterTank.getFluidAmount());
        structure("fusion_steam", "minecraft:item/blaze_powder", FusionReactorMultiblockData.class,
                r -> r.steamTank.getStored());
        structure("fusion_injection", "minecraft:item/blaze_powder", FusionReactorMultiblockData.class,
                r -> r.getInjectionRate());
        structure("fission_water", "minecraft:item/blaze_rod", FissionReactorMultiblockData.class,
                r -> r.fluidCoolantTank.getFluidAmount());
        structure("fission_gas_coolant", "minecraft:item/blaze_rod", FissionReactorMultiblockData.class,
                r -> r.gasCoolantTank.getStored());
        structure("fission_heated", "minecraft:item/blaze_rod", FissionReactorMultiblockData.class,
                r -> r.heatedCoolantTank.getStored());
        structure("fission_temperature", "minecraft:item/blaze_rod", FissionReactorMultiblockData.class,
                r -> Measurements.whole(r.heatCapacitor.getTemperature()));
        structure("fission_boil_efficiency", "minecraft:item/water_bucket", FissionReactorMultiblockData.class,
                r -> Measurements.whole(r.getBoilEfficiency() * 10_000));
        structure("fission_forced_shutdown", "minecraft:item/blaze_rod", FissionReactorMultiblockData.class,
                r -> flag(r.isForceDisabled()));
        structure("turbine_power_fe", "minecraft:item/feather", TurbineMultiblockData.class,
                r -> QuestweftMekanism.forgeEnergy(r.getProductionRate()));
        structure("turbine_power", "minecraft:item/feather", TurbineMultiblockData.class,
                r -> r.getProductionRate().longValue());
        structure("turbine_condensate", "minecraft:item/feather", TurbineMultiblockData.class,
                r -> r.ventTank.getFluidAmount());
        structure("turbine_steam", "minecraft:item/feather", TurbineMultiblockData.class,
                r -> r.gasTank.getStored());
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
        structure("turbine_formed", "minecraft:item/feather", TurbineMultiblockData.class, t -> 1);
        structure("turbine_blades", "minecraft:item/feather", TurbineMultiblockData.class, t -> t.blades);
        structure("turbine_condensers", "minecraft:item/feather", TurbineMultiblockData.class, t -> t.condensers);
        structure("turbine_coils", "minecraft:item/feather", TurbineMultiblockData.class, t -> t.coils);
        structure("turbine_vents", "minecraft:item/feather", TurbineMultiblockData.class, t -> t.vents);
        structure("turbine_input", "minecraft:item/feather", TurbineMultiblockData.class, t -> t.lastSteamInput);
        structure("fusion_formed", "minecraft:item/blaze_powder", FusionReactorMultiblockData.class, r -> 1);
        structure("fission_formed", "minecraft:item/blaze_rod", FissionReactorMultiblockData.class, r -> 1);
        structure("turbine_flow", "minecraft:item/feather", TurbineMultiblockData.class,
                turbine -> turbine.clientFlow);
    }
}
