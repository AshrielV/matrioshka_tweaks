package matrioshka.tweaks.collapse;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import matrioshka.tweaks.MatrioshkaTweaks;
import matrioshka.tweaks.TweaksConfig;
import matrioshka.tweaks.compat.infinity.InfinityCompat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Ultimate Stone as a stabilizer. While a stabilizer block sits within {@code stabilizer.radius}
 * (5) blocks of an Infinite Dimensions portal, the world that portal leads to is stable: its
 * collapse timer counts as anchored, with no anchor. Stones are found when placed and when
 * right-clicked, then checked once a second while their chunk is loaded, so a portal lit or given
 * a new book next to one later is stabilized too, and a stone that is gone, or a portal no longer
 * in range, stops counting at the next check. The world then follows the normal anchor rules
 * again, unless another stone or a paying anchor still holds it. A stone in an unloaded chunk
 * keeps the worlds it had at its last check. Right-clicking one with an empty hand lists the
 * worlds of the portals in range; with no portal in range it does nothing.
 */
public final class Stabilizer {
    private Stabilizer() {}

    public static boolean isStabilizer(BlockState state) {
        List<? extends String> ids = TweaksConfig.STABILIZER_BLOCKS.get();
        if (ids.isEmpty()) {
            return false;
        }
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        return id != null && ids.contains(id.toString());
    }

    /** Collapsible worlds behind the portal blocks within range of pos, with one portal block each. */
    static Map<ResourceLocation, BlockPos> portalsNear(ServerLevel level, BlockPos pos) {
        Map<ResourceLocation, BlockPos> out = new LinkedHashMap<>();
        int r = TweaksConfig.STABILIZER_RADIUS.get();
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-r, -r, -r), pos.offset(r, r, r))) {
            if (!level.isLoaded(p)) {
                continue;
            }
            BlockEntity be = level.getBlockEntity(p);
            if (be == null) {
                continue;
            }
            ResourceLocation dim = InfinityCompat.portalDimension(be);
            if (dim != null && TweaksConfig.isCollapsible(dim) && !out.containsKey(dim)) {
                out.put(dim, p.immutable());
            }
        }
        return out;
    }

    /** Records which worlds this stone now holds. Collapsed worlds stay collapsed. */
    static void stabilize(MinecraftServer server, CollapseData data, GlobalPos stone, Map<ResourceLocation, BlockPos> portals) {
        Set<ResourceLocation> before = data.stabilizers().getOrDefault(stone, Set.of());
        for (ResourceLocation dim : portals.keySet()) {
            if (!data.isStable(dim)) {
                MatrioshkaTweaks.LOGGER.info("{} is stable while the stabilizer at {} stays", dim, stone);
            }
        }
        data.setStabilizer(stone, portals.keySet());
        for (ResourceLocation dim : before) {
            if (!data.isStable(dim)) {
                MatrioshkaTweaks.LOGGER.info("{} is no longer held by the stabilizer at {}", dim, stone);
            }
        }
    }

    /** Once a second: re-check every known stone whose chunk is loaded; forget ones that are gone. */
    static void tick(MinecraftServer server, CollapseData data) {
        if (TweaksConfig.STABILIZER_BLOCKS.get().isEmpty()) {
            return;
        }
        for (GlobalPos g : List.copyOf(data.stabilizers().keySet())) {
            ServerLevel level = server.getLevel(g.dimension());
            if (level == null || !level.isLoaded(g.pos())) {
                continue;
            }
            if (!isStabilizer(level.getBlockState(g.pos()))) {
                Set<ResourceLocation> lost = data.stabilizers().remove(g);
                data.setDirty();
                MatrioshkaTweaks.LOGGER.info("Stabilizer at {} is gone; it no longer holds {}", g, lost);
                continue;
            }
            stabilize(server, data, g, portalsNear(level, g.pos()));
        }
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !InfinityCompat.isLoaded()
                || !isStabilizer(event.getPlacedBlock())) {
            return;
        }
        Map<ResourceLocation, BlockPos> portals = portalsNear(level, event.getPos());
        CollapseData data = CollapseData.get(level.getServer());
        stabilize(level.getServer(), data, GlobalPos.of(level.dimension(), event.getPos().immutable()), portals);
    }

    @SubscribeEvent
    public static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getLevel() instanceof ServerLevel level)
                || !InfinityCompat.isLoaded()) {
            return;
        }
        Player player = event.getEntity();
        if (!player.getMainHandItem().isEmpty() || !isStabilizer(level.getBlockState(event.getPos()))) {
            return;
        }
        Map<ResourceLocation, BlockPos> portals = portalsNear(level, event.getPos());
        if (portals.isEmpty()) {
            return;
        }
        CollapseData data = CollapseData.get(level.getServer());
        stabilize(level.getServer(), data, GlobalPos.of(level.dimension(), event.getPos().immutable()), portals);

        MutableComponent msg = Component.translatable("message.matrioshka_tweaks.stabilizer_list",
            level.getBlockState(event.getPos()).getBlock().getName());
        for (Map.Entry<ResourceLocation, BlockPos> e : portals.entrySet()) {
            CollapseData.Record r = data.get(e.getKey());
            BlockPos p = e.getValue();
            String key = r != null && r.collapsed
                ? "message.matrioshka_tweaks.stabilizer_entry.collapsed"
                : "message.matrioshka_tweaks.stabilizer_entry";
            msg.append("\n").append(Component.translatable(key, e.getKey().toString(),
                p.getX() + " " + p.getY() + " " + p.getZ()));
        }
        player.displayClientMessage(msg.withStyle(ChatFormatting.AQUA), false);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }
}
