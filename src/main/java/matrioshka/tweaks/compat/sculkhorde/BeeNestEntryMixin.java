package matrioshka.tweaks.compat.sculkhorde;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps a saved bee nest, unchecked, while its chunk is not loaded. Moved unchanged from sculkhordeunloadedfix 1.0.0. */
@Mixin(targets = "com.github.sculkhorde.core.ModSavedData$BeeNestEntry", remap = false)
public abstract class BeeNestEntryMixin {
    @Shadow
    public abstract ServerLevel getDimension();

    @Shadow
    public abstract BlockPos getPosition();

    @Inject(method = "isEntryValid()Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void matrioshka_tweaks$keepUnloaded(CallbackInfoReturnable<Boolean> cir) {
        ServerLevel level = this.getDimension();
        BlockPos pos = this.getPosition();
        if (level != null && pos != null && !level.isLoaded(pos)) {
            cir.setReturnValue(true);
        }
    }
}
