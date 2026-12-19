package matrioshka.tweaks.compat.supplementaries;

import matrioshka.tweaks.pipegas.FaucetGas;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * An open Supplementaries faucet pours through FaucetBlockTile.tryExtract, which returns the
 * ticks to wait before the next pour (0 when nothing poured). For a tank of liquid gas this
 * answers first and pours the gas into the world below (see FaucetGas); visual-only calls and
 * everything else go through Supplementaries' code unchanged.
 */
@Mixin(targets = "net.mehvahdjukaar.supplementaries.common.block.tiles.FaucetBlockTile", remap = false)
public abstract class FaucetGasMixin {
    @Inject(
        method = "tryExtract(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)I",
        at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void matrioshka_tweaks$pourGas(Level level, BlockPos pos, BlockState state, boolean justVisual,
                                           CallbackInfoReturnable<Integer> cir) {
        if (justVisual) {
            return;
        }
        int wait = FaucetGas.pour(level, pos, state);
        if (wait >= 0) {
            cir.setReturnValue(wait);
        }
    }
}
