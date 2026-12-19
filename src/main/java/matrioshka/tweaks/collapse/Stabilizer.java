package matrioshka.tweaks.collapse;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
 * Ultimate Stone as a stabilizer. A stabilizer block within {@code stabilizer.radius} (5) blocks
 * of an Infinite Dimensions portal makes the world that portal leads to stable for good: the
 * record is marked stable, its collapse timer stops and never runs again, with no anchor. The
 * mark stays even if the portal or the stone is later changed or removed. Stones are found when
 * placed and when right-clicked, then checked once a second while their chunk is loaded, so a
 * portal lit or re-booked next to one later is stabilized too. Right-clicking one with an empty
 * hand lists the worlds of the portals in range; with no portal in range it does nothing.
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

    /** Marks these worlds stable for good. Collapsed worlds stay collapsed. */
    static void stabilize(MinecraftServer server, CollapseData data, Map<ResourceLocation, BlockPos> portals, BlockPos stone) {
        for (ResourceLocation dim : portals.keySet()) {
            CollapseData.Record r = data.getOrCreate(dim);
            if (r.collapsed || r.stable) {
                continue;
            }
            r.stable = true;
            data.setDirty();
            if (r.crumbleSent) {
                r.crumbleSent = false;
                CollapseSound.stopAll(server, dim);
            }
            MatrioshkaTweaks.LOGGER.info("{} is stable for good (stabilizer at {})", dim, stone);
        }
    }

    /** Once a second: re-check every known stone whose chunk is loaded; forget ones that are gone. */
    static void tick(MinecraftServer server, CollapseData data) {
        if (TweaksConfig.STABILIZER_BLOCKS.get().isEmpty()) {
            return;
        }
        Iterator<GlobalPos> it = data.stabilizers().iterator();
        while (it.hasNext()) {
            GlobalPos g = it.next();
            ServerLevel level = server.getLevel(g.dimension());
            if (level == null || !level.isLoaded(g.pos())) {
                continue;
            }
            if (!isStabilizer(level.getBlockState(g.pos()))) {
                it.remove();
                data.setDirty();
                continue;
            }
            stabilize(server, data, portalsNear(level, g.pos()), g.pos());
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
        data.addStabilizer(GlobalPos.of(level.dimension(), event.getPos().immutable()));
        stabilize(level.getServer(), data, portals, event.getPos());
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
        data.addStabilizer(GlobalPos.of(level.dimension(), event.getPos().immutable()));
        stabilize(level.getServer(), data, portals, event.getPos());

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
