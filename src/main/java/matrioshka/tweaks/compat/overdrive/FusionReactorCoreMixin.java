package matrioshka.tweaks.compat.overdrive;

import de.wutzuket.create_overdrive.blocks.FusionReactor.FusionReactorStructure;
import matrioshka.tweaks.TweaksConfig;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Create: Overdrive's Fusion Reactor burns its burn rate (0 to 100) in mB of fuel every server
 * tick: FusionReactorCoreBlockEntity.tick() calls structure.consumeFluidFromInputsAmount(burnrate,
 * fuel), and the reactor runs while that drains something. This scales the amount by
 * overdrive.fusionFuelMultiplier (0.12 by default). The power the reactor makes still follows the
 * burn rate, so only the fuel use changes.
 *
 * Fluids drain in whole mB, so the fraction owed carries over between ticks and is drained once
 * it reaches 1 mB. On a tick that owes less than 1 mB, the reactor keeps running if the last drain
 * found fuel. With the multiplier at 1.0 this drains exactly what Overdrive does.
 */
@Mixin(targets = "de.wutzuket.create_overdrive.blocks.FusionReactor.FusionReactorCoreBlockEntity", remap = false)
public abstract class FusionReactorCoreMixin {
    @Unique
    private double matrioshka_tweaks$fuelOwed;
    @Unique
    private boolean matrioshka_tweaks$fuelled;

    @Redirect(
        method = "tick()V",
        at = @At(
            value = "INVOKE",
            target = "Lde/wutzuket/create_overdrive/blocks/FusionReactor/FusionReactorStructure;consumeFluidFromInputsAmount(FLnet/minecraft/world/level/material/Fluid;)I"
        ),
        remap = false,
        require = 0
    )
    private int matrioshka_tweaks$scaledFuel(FusionReactorStructure structure, float burnrate, Fluid fluid) {
        if (burnrate <= 0 || fluid == null) {
            matrioshka_tweaks$fuelOwed = 0;
            matrioshka_tweaks$fuelled = false;
            return structure.consumeFluidFromInputsAmount(burnrate, fluid);
        }
        matrioshka_tweaks$fuelOwed += burnrate * multiplier();
        int whole = (int) matrioshka_tweaks$fuelOwed;
        if (whole < 1) {
            return matrioshka_tweaks$fuelled ? 1 : 0;
        }
        int drained = structure.consumeFluidFromInputsAmount(whole, fluid);
        if (drained > 0) {
            matrioshka_tweaks$fuelOwed -= drained;
            matrioshka_tweaks$fuelled = true;
        } else {
            // Out of fuel: don't build up a debt, just try again next tick.
            matrioshka_tweaks$fuelOwed = Math.min(matrioshka_tweaks$fuelOwed, whole);
            matrioshka_tweaks$fuelled = false;
        }
        return drained;
    }

    @Unique
    private static double multiplier() {
        try {
            return TweaksConfig.FUSION_FUEL_MULTIPLIER.get();
        } catch (IllegalStateException notLoaded) {
            return TweaksConfig.FUSION_FUEL_MULTIPLIER.getDefault();
        }
    }
}
