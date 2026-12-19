package matrioshka.tweaks.compat.create;

import com.simibubi.create.content.fluids.OpenEndedPipe;
import matrioshka.tweaks.pipegas.PipeGas;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Create's open pipe end takes fluid through its inner handler's fill(). A fluid with no block,
 * like MATRIOSHKA's liquid gases, is accepted at the pipe's full flow and simply deleted. For the
 * fluids listed in pipeGas.fluids this runs first and answers fill() itself: it takes only as much
 * as the open end may release this tick and turns it into the matching gas (see PipeGas). Every
 * other fluid goes through Create's code unchanged.
 */
@Mixin(targets = "com.simibubi.create.content.fluids.OpenEndedPipe$OpenEndFluidHandler", remap = false)
public abstract class OpenPipeGasMixin {
    @Shadow(remap = false)
    @Final
    OpenEndedPipe this$0;

    @Unique
    private final PipeGas.Valve matrioshka_tweaks$valve = new PipeGas.Valve();

    @Inject(
        method = "fill(Lnet/minecraftforge/fluids/FluidStack;Lnet/minecraftforge/fluids/capability/IFluidHandler$FluidAction;)I",
        at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void matrioshka_tweaks$pipeGas(FluidStack resource, IFluidHandler.FluidAction action,
                                          CallbackInfoReturnable<Integer> cir) {
        int taken = PipeGas.fill(this$0.getWorld(), this$0.getPos(), this$0.getOutputPos(), resource,
            action.simulate(), matrioshka_tweaks$valve);
        if (taken >= 0) {
            cir.setReturnValue(taken);
        }
    }
}
