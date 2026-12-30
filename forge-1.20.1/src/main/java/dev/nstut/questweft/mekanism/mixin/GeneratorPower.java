package dev.nstut.questweft.mekanism.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.nstut.questweft.api.ResourceEvents;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.energy.IEnergyConversionHelper;
import mekanism.api.math.FloatingLong;
import mekanism.common.capabilities.energy.BasicEnergyContainer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = {
        "mekanism.generators.common.tile.TileEntitySolarGenerator",
        "mekanism.generators.common.tile.TileEntityWindGenerator",
        "mekanism.generators.common.tile.TileEntityGasGenerator"}, remap = false)
abstract class GeneratorPower {
    @WrapOperation(method = "onUpdateServer", at = @At(value = "INVOKE",
            target = "Lmekanism/common/capabilities/energy/BasicEnergyContainer;insert(Lmekanism/api/math/FloatingLong;Lmekanism/api/Action;Lmekanism/api/AutomationType;)Lmekanism/api/math/FloatingLong;"),
            require = 1, allow = 2)
    private FloatingLong questweft$generate(BasicEnergyContainer container, FloatingLong offer, Action action,
            AutomationType mode, Operation<FloatingLong> insert) {
        FloatingLong rejected = insert.call(container, offer, action, mode);
        if (action.execute() && mode == AutomationType.INTERNAL && offer.compareTo(rejected) > 0) {
            var fe = IEnergyConversionHelper.INSTANCE.feConversion();
            if (fe.isEnabled()) ResourceEvents.generated((BlockEntity) (Object) this, this,
                    fe.convertToAsLong(offer.subtract(rejected)));
        }
        return rejected;
    }
}
