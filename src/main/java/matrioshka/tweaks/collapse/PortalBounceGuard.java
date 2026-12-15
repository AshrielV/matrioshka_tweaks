package matrioshka.tweaks.collapse;

import matrioshka.tweaks.compat.infinity.InfinityCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Stops the "bounce" off a portal whose world was erased.
 *
 * <p>When an Infinite Dimensions portal leads to a world that no longer exists (erased by a
 * Reset Charge or by our collapse), Infinite Dimensions 2.7.3 doesn't cancel the trip: its
 * {@code EntityMixin} swaps the destination for the level the entity is already in, and its
 * {@code InfinityPortal.getTeleportTarget} returns the entity's own position. So the player
 * "changes dimension" from the overworld to the overworld. The client then tears down and rebuilds
 * its whole world, with shader pipelines (Oculus, Flywheel) recompiled, only to land where it
 * started. That rebuild is where the game died on 2026-12-14.
 *
 * <p>This cancels that same-level trip before it starts, so nothing is rebuilt, and sends the
 * player Infinite Dimensions' own message for it ({@code error.infinity.portal.deleted}). It only
 * acts when the destination is the entity's current level and a portal the entity is touching
 * leads to a world that is gone or timebombed, so every other trip, Infinity's other portal
 * errors included, is left alone.
 */
public final class PortalBounceGuard {
    private PortalBounceGuard() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onTravel(EntityTravelToDimensionEvent event) {
        Entity entity = event.getEntity();
        if (event.isCanceled() || !(entity.level() instanceof ServerLevel from)) {
            return;
        }
        if (!event.getDimension().equals(from.dimension()) || !InfinityCompat.isLoaded()) {
            return;
        }
        ResourceLocation target = erasedTargetTouched(from, entity);
        if (target == null) {
            return;
        }
        event.setCanceled(true);
        if (entity instanceof ServerPlayer player) {
            player.displayClientMessage(Component.translatable("error.infinity.portal.deleted"), false);
        }
    }

    /** The erased world behind a portal block the entity is inside, or null if there is none. */
    private static ResourceLocation erasedTargetTouched(ServerLevel level, Entity entity) {
        AABB box = entity.getBoundingBox().deflate(1.0E-7);
        for (BlockPos pos : BlockPos.betweenClosed(
                BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be == null) {
                continue;
            }
            ResourceLocation target = InfinityCompat.portalDimension(be);
            if (target == null) {
                continue;
            }
            ServerLevel targetLevel = CollapseEvents.level(level.getServer(), target);
            if (targetLevel == null || InfinityCompat.isTimebombed(targetLevel)) {
                return target;
            }
        }
        return null;
    }
}
