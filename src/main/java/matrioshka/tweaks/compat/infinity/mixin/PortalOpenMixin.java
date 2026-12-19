package matrioshka.tweaks.compat.infinity.mixin;

import matrioshka.tweaks.collapse.PortalRules;
import net.codexarchonic.infinity.block.entity.InfinityPortalBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Every Infinite Dimensions portal block opens and closes through
 * {@code InfinityPortalBlockEntity.setOpen(boolean)}. This hands the value to PortalRules first,
 * which keeps a portal to a collapsed world closed and, for a world that collapses, lets only a
 * key open it. Closing is never changed.
 */
@Mixin(targets = "net.codexarchonic.infinity.block.entity.InfinityPortalBlockEntity", remap = false)
public abstract class PortalOpenMixin {
    @ModifyVariable(method = "setOpen(Z)V", at = @At("HEAD"), argsOnly = true, remap = false, require = 0)
    private boolean matrioshka_tweaks$filterOpen(boolean open) {
        if (!open) {
            return false;
        }
        Object self = this;
        return PortalRules.filterOpen((BlockEntity) self, ((InfinityPortalBlockEntity) self).getDimension(), true);
    }
}
