package matrioshka.tweaks.collapse;

import matrioshka.tweaks.TweaksConfig;
import matrioshka.tweaks.compat.infinity.InfinityCompat;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageType;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Ramps the Reset Charge damage. Infinite Dimensions deals {@code infinity:world_ceased} damage
 * every 4 ticks once a world is 200 ticks past its erase: 1 point, then 2 points after 400 ticks,
 * and no more. Hurt cooldown lets one of those land about every 12 ticks. From 400 ticks on, this
 * doubles each landed hit (2, 4, 8, 16 ...) before armor, so armor and Protection can't hold it off.
 */
public final class CollapseDamage {
    private static final ResourceKey<DamageType> WORLD_CEASED =
        ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(InfinityCompat.MODID, "world_ceased"));
    private static final int RAMP_START = 400;
    private static final int LANDED_HIT_INTERVAL = 12;
    private static final int MAX_DOUBLINGS = 30;

    private CollapseDamage() {}

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        if (!TweaksConfig.RAMP_DAMAGE.get() || !event.getSource().is(WORLD_CEASED)
            || !(event.getEntity().level() instanceof ServerLevel level)) {
            return;
        }
        int progress = InfinityCompat.timebombProgress(level);
        if (progress <= RAMP_START) {
            return;
        }
        int doublings = Math.min(MAX_DOUBLINGS, (progress - RAMP_START) / LANDED_HIT_INTERVAL);
        event.setAmount(event.getAmount() * (float) (1L << doublings));
    }
}
