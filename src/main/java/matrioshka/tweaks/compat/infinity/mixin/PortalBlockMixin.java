package matrioshka.tweaks.compat.infinity.mixin;

import matrioshka.tweaks.collapse.PortalRules;
import net.codexarchonic.infinity.block.entity.InfinityPortalBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Turns a portal key away from a portal whose world collapsed, before Infinite Dimensions uses the
 * key and makes the world again from its id. {@code m_6227_} is {@code use} (right-click with the
 * key) and {@code m_7892_} is {@code entityInside} (a thrown key), by their SRG names, which is
 * what the Infinite Dimensions jar and a running server use.
 */
@Mixin(targets = "net.codexarchonic.infinity.block.custom.InfinityPortalBlock", remap = false)
public abstract class PortalBlockMixin {
    @Inject(method = "m_6227_", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void matrioshka_tweaks$keyUse(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof InfinityPortalBlockEntity portal
                && PortalRules.stopKeyUse(level, pos, player, portal.getDimension())) {
            cir.setReturnValue(InteractionResult.PASS);
        }
    }

    @Inject(method = "m_7892_", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void matrioshka_tweaks$keyItem(BlockState state, Level level, BlockPos pos, Entity entity, CallbackInfo ci) {
        if (!(entity instanceof ItemEntity item)) {
            return;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof InfinityPortalBlockEntity portal
                && PortalRules.stopKeyItem(level, pos, item, portal.getDimension())) {
            ci.cancel();
        }
    }
}
