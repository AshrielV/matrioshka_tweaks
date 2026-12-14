package matrioshka.tweaks.collapse;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import matrioshka.tweaks.MatrioshkaTweaks;
import matrioshka.tweaks.TweaksConfig;
import matrioshka.tweaks.compat.infinity.InfinityCompat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.server.ServerLifecycleHooks;

/**
 * The 5-minute collapse. Each matching world collapses a set time after its first entry,
 * through the Reset Charge's own erase, unless an anchor has paid for it recently.
 */
public final class CollapseEvents {
    private static final int CHECK_INTERVAL = 20;
    /** A payment this recent counts as "anchored right now", so no warnings are sent. */
    private static final long ANCHORED_WINDOW = 40;

    private CollapseEvents() {}

    private static boolean active() {
        return InfinityCompat.isLoaded() && TweaksConfig.COLLAPSE_ENABLED.get();
    }

    public static ServerLevel level(MinecraftServer server, ResourceLocation id) {
        return server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            onEnter(player, event.getTo());
        }
    }

    @SubscribeEvent
    public static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            onEnter(player, player.level().dimension());
        }
    }

    private static void onEnter(ServerPlayer player, ResourceKey<Level> key) {
        if (!active()) {
            return;
        }
        ResourceLocation id = key.location();
        if (!TweaksConfig.isCollapsible(id)) {
            return;
        }
        MinecraftServer server = player.server;
        ServerLevel level = level(server, id);
        CollapseData data = CollapseData.get(server);
        CollapseData.Record record = data.getOrCreate(id);
        long now = CollapseData.now(server);

        if (record.collapsed) {
            if (level == null || InfinityCompat.isTimebombed(level)) {
                return;
            }
            // Infinite Dimensions restored this world, so it starts over.
            data.resetRecord(record);
        } else if (level != null && InfinityCompat.isTimebombed(level)) {
            // Someone used a Reset Charge by hand.
            record.collapsed = true;
            data.setDirty();
            return;
        }

        if (!record.started()) {
            record.firstEntry = now;
            data.setDirty();
            MatrioshkaTweaks.LOGGER.info("{} entered {} for the first time; it collapses in {} ticks unless anchored",
                player.getGameProfile().getName(), id, TweaksConfig.COLLAPSE_DELAY_TICKS.get());
            player.displayClientMessage(Component.translatable("message.matrioshka_tweaks.first_entry",
                formatTicks(TweaksConfig.COLLAPSE_DELAY_TICKS.get())).withStyle(ChatFormatting.LIGHT_PURPLE), false);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !active()) {
            return;
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        long now = CollapseData.now(server);
        if (now % CHECK_INTERVAL != 0) {
            return;
        }
        long delay = TweaksConfig.COLLAPSE_DELAY_TICKS.get();
        long grace = TweaksConfig.ANCHOR_GRACE_TICKS.get();
        CollapseData data = CollapseData.get(server);

        List<CollapseData.Record> due = new ArrayList<>();
        for (CollapseData.Record r : data.all()) {
            if (r.collapsed || !r.started()) {
                continue;
            }
            long deadline = r.deadline(delay, grace);
            if (now >= deadline) {
                due.add(r);
            } else {
                warn(server, r, now, deadline);
            }
        }
        for (CollapseData.Record r : due) {
            collapse(server, data, r);
        }
    }

    private static void warn(MinecraftServer server, CollapseData.Record r, long now, long deadline) {
        boolean anchored = r.lastPaid != CollapseData.NEVER && now - r.lastPaid <= ANCHORED_WINDOW;
        long remainingSeconds = (deadline - now + 19) / 20;
        int threshold = Integer.MAX_VALUE;
        for (Integer t : TweaksConfig.WARN_AT_SECONDS.get()) {
            if (remainingSeconds <= t && t < threshold) {
                threshold = t;
            }
        }
        if (anchored || threshold == Integer.MAX_VALUE) {
            r.lastWarn = Integer.MAX_VALUE;
            return;
        }
        if (threshold >= r.lastWarn) {
            return;
        }
        r.lastWarn = threshold;
        ServerLevel level = level(server, r.dimension);
        if (level == null) {
            return;
        }
        boolean lostAnchor = r.lastPaid != CollapseData.NEVER && r.lastPaid + TweaksConfig.ANCHOR_GRACE_TICKS.get() >= deadline;
        Component msg = Component.translatable(lostAnchor ? "message.matrioshka_tweaks.warn_anchor" : "message.matrioshka_tweaks.warn",
            remainingSeconds).withStyle(ChatFormatting.RED);
        for (ServerPlayer p : level.players()) {
            p.displayClientMessage(msg, false);
        }
    }

    private static void collapse(MinecraftServer server, CollapseData data, CollapseData.Record r) {
        ServerLevel level = level(server, r.dimension);
        boolean erased = false;
        if (level != null) {
            if (InfinityCompat.isTimebombed(level)) {
                erased = true;
            } else {
                erased = InfinityCompat.eraseWorld(level);
            }
        }
        if (!erased) {
            CollapseFiles.deleteDatapack(server, r.dimension);
        }
        r.collapsed = true;
        r.anchor = null;
        data.setDirty();
        MatrioshkaTweaks.LOGGER.info("{} collapsed ({})", r.dimension, erased ? "Reset Charge" : "datapack deleted directly");
        if (level != null) {
            Component msg = Component.translatable("message.matrioshka_tweaks.collapsing").withStyle(ChatFormatting.DARK_RED);
            for (ServerPlayer p : level.players()) {
                p.displayClientMessage(msg, false);
            }
        }
    }

    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        if (TweaksConfig.DELETE_REGION_FILES.get()) {
            CollapseFiles.deleteCollapsedRegions(event.getServer());
        }
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        CollapseData data = CollapseData.get(server);
        Iterator<CollapseData.Record> it = data.all().iterator();
        while (it.hasNext()) {
            CollapseData.Record r = it.next();
            if (r.collapsed && level(server, r.dimension) == null) {
                it.remove();
                data.setDirty();
            }
        }
    }

    /** m:ss for a tick count. */
    public static String formatTicks(long ticks) {
        long seconds = Math.max(0, ticks) / 20;
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }
}
