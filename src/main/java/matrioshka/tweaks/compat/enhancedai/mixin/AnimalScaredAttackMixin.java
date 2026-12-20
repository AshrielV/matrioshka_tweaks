package matrioshka.tweaks.compat.enhancedai.mixin;

import matrioshka.tweaks.compat.enhancedai.AnimalKnockbackFix;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Clears old "Animal knockback" copies before Enhanced AI adds its new one (see {@link AnimalKnockbackFix}). */
@Mixin(targets = "insane96mcp.enhancedai.modules.animal.AnimalScaredAttack", remap = false)
public abstract class AnimalScaredAttackMixin {
    @Inject(method = "onEntityJoinLevel(Lnet/minecraftforge/event/entity/EntityJoinLevelEvent;)V",
        at = @At("HEAD"), remap = false, require = 0)
    private void matrioshka_tweaks$clearOldKnockback(EntityJoinLevelEvent event, CallbackInfo ci) {
        AnimalKnockbackFix.removeOldCopies(event.getEntity());
    }
}
