package matrioshka.tweaks.attributes.mixin;

import matrioshka.tweaks.attributes.AttributeTrim;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Trims runaway attribute modifier lists before vanilla reads them (see {@link AttributeTrim}).
 * {@code m_7378_} is LivingEntity.readAdditionalSaveData by its SRG name, which is what the
 * production server runs; this jar has no refmap.
 */
@Mixin(value = LivingEntity.class, remap = false)
public abstract class LivingEntityAttributeTrimMixin {
    @Inject(method = "m_7378_(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("HEAD"), remap = false, require = 0)
    private void matrioshka_tweaks$trimAttributes(CompoundTag tag, CallbackInfo ci) {
        AttributeTrim.trim((LivingEntity) (Object) this, tag);
    }
}
