package matrioshka.tweaks.compat.create;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.drill.DrillBlockEntity;
import matrioshka.tweaks.spill.DrillSpill;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Create's BlockBreakingKineticBlockEntity.tick() returns early on a block with hardness -1, so
 * a Mechanical Drill facing Ultimate Stone does nothing. This runs at the start of every tick and,
 * for Mechanical Drills only (not saws), hands the drill's speed to DrillSpill, which spills
 * Randomium items while the block in front is a spill block. The drill's own breaking code is
 * left as it is.
 */
@Mixin(targets = "com.simibubi.create.content.kinetics.base.BlockBreakingKineticBlockEntity", remap = false)
public abstract class DrillSpillMixin {
    @Unique
    private final double[] matrioshka_tweaks$spillOwed = new double[1];

    @Inject(method = "tick()V", at = @At("HEAD"), remap = false, require = 0)
    private void matrioshka_tweaks$spill(CallbackInfo ci) {
        Object self = this;
        if (!(self instanceof DrillBlockEntity)) {
            return;
        }
        BlockEntity be = (BlockEntity) self;
        if (be.getLevel() == null || be.getLevel().isClientSide) {
            return;
        }
        DrillSpill.tick(be, ((KineticBlockEntity) self).getSpeed(), matrioshka_tweaks$spillOwed);
    }
}
