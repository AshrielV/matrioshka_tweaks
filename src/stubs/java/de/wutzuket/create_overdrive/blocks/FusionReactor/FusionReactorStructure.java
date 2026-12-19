package de.wutzuket.create_overdrive.blocks.FusionReactor;

import net.minecraft.world.level.material.Fluid;

/**
 * Compile-only stand-in for Create: Overdrive's FusionReactorStructure (3.0.3), with only the
 * method the fuel mixin calls. Left out of the jar; the real class is used at runtime.
 */
public class FusionReactorStructure {
    /**
     * Drains max(1, ceil(amount)) mB of the fuel from the reactor's inputs, if they hold more
     * than that, and returns the amount drained (0 if they didn't).
     */
    public int consumeFluidFromInputsAmount(float amount, Fluid fluid) {
        throw new AssertionError("stub");
    }
}
