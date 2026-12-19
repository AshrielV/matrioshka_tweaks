package matrioshka.tweaks.collapse;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import matrioshka.tweaks.MatrioshkaTweaks;
import matrioshka.tweaks.ModRegistry;
import matrioshka.tweaks.TweaksConfig;
import matrioshka.tweaks.anchor.AnchorChunks;
import matrioshka.tweaks.compat.infinity.InfinityCompat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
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
 * The collapse. Each matching world gets a set time (5 minutes) on its first entry. That time
 * counts down every second no anchor pays for the world in full, and counts back up, to the same
 * cap, every second one does. At zero the world collapses through the Reset Charge's own erase.
 * A world with no paying anchor is "unstable": players are told when they enter it or when its
 * anchor stops paying (at most once every 10 seconds), and again 30 seconds before it collapses.
 */
public final class CollapseEvents {
    private static final int CHECK_INTERVAL = TweaksConfig.ANCHOR_WINDOW_TICKS;
    /** Shortest gap between two "unstable" messages sent because an anchor stopped paying (10 seconds). */
    private static final long UNSTABLE_MESSAGE_GAP = 200;

    private CollapseEvents() {}

    private static boolean active() {
        return InfinityCompat.isLoaded() && TweaksConfig.COLLAPSE_ENABLED.get();
    }

    public static ServerLevel level(MinecraftServer server, ResourceLocation id) {
        return server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    /**
     * True if an anchor paid in full for the current second. Anchors settle on the same
     * game-time boundaries as this check, so a paid second is never older than one window.
     */
    public static boolean anchored(CollapseData.Record r, long now) {
        return r.lastPaid != CollapseData.NEVER && now - r.lastPaid < TweaksConfig.ANCHOR_WINDOW_TICKS;
    }

    private static long maxTicks() {
        return TweaksConfig.COLLAPSE_DELAY_TICKS.get();
    }

    /**
     * Gives a record saved before 1.0.3 (a fixed deadline) a time left, from that deadline,
     * capped at the delay.
     */
    private static void ensureTimer(CollapseData data, CollapseData.Record r, long now) {
        if (!r.started() || r.leftAt != CollapseData.NEVER) {
            return;
        }
        long delay = maxTicks();
        long deadline = r.firstEntry + delay;
        if (r.lastPaid != CollapseData.NEVER) {
            deadline = Math.max(deadline, r.lastPaid + delay);
        }
        r.left = Math.max(0, Math.min(delay, deadline - now));
        r.leftAt = now;
        data.setDirty();
    }

    /** Ticks left before the world collapses, as of now. */
    public static long ticksLeft(CollapseData data, CollapseData.Record r, long now) {
        ensureTimer(data, r, now);
        return r.timeLeft(now, anchored(r, now), maxTicks());
    }

    // ---- entering ----

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CollapseSound.stopUnlessIn(player, event.getTo().location());
            onEnter(player, event.getTo());
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CollapseSound.stop(player);
        }
    }

    @SubscribeEvent
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        CollapseSound.forget(event.getEntity().getUUID());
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
            if (TweaksConfig.PERMANENT_COLLAPSE.get()) {
                // The world came back anyway (the portals won't open to it, so likely /warp): erase it again.
                MatrioshkaTweaks.LOGGER.warn("{} entered {}, which collapsed for good; erasing it again",
                    player.getGameProfile().getName(), id);
                player.displayClientMessage(Component.translatable("message.matrioshka_tweaks.collapsed_for_good")
                    .withStyle(ChatFormatting.DARK_RED), false);
                erase(server, level, id);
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
            record.left = maxTicks();
            record.leftAt = now;
            data.setDirty();
            MatrioshkaTweaks.LOGGER.info("{} entered {} for the first time; it collapses in {} ticks unless anchored",
                player.getGameProfile().getName(), id, TweaksConfig.COLLAPSE_DELAY_TICKS.get());
        }
        if (!anchored(record, now) && !data.isStable(id)) {
            long left = ticksLeft(data, record, now);
            MatrioshkaTweaks.LOGGER.debug("{} entered {}: {} ticks until collapse", player.getGameProfile().getName(), id, left);
            player.displayClientMessage(unstable(left), false);
            if (left <= TweaksConfig.CRUMBLE_WARNING_SECONDS.get() * 20L) {
                player.displayClientMessage(crumbling(), false);
                CollapseSound.start(player, id);
            }
        }
    }

    // ---- the timer ----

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
        CollapseData data = CollapseData.get(server);
        long crumbleTicks = TweaksConfig.CRUMBLE_WARNING_SECONDS.get() * 20L;

        Stabilizer.tick(server, data);

        List<CollapseData.Record> due = new ArrayList<>();
        for (CollapseData.Record r : data.all()) {
            if (r.collapsed || !r.started()) {
                continue;
            }
            ServerLevel recordLevel = level(server, r.dimension);
            if (recordLevel != null && InfinityCompat.isTimebombed(recordLevel)) {
                // A Reset Charge used by hand: that counts as the collapse.
                r.collapsed = true;
                r.anchor = null;
                data.setDirty();
                MatrioshkaTweaks.LOGGER.info("{} was erased by a Reset Charge; it counts as collapsed", r.dimension);
                continue;
            }
            ensureTimer(data, r, now);
            // A world held by a stabilizer counts as anchored: its time winds back up while it lasts.
            boolean anchored = anchored(r, now) || data.isStable(r.dimension);
            r.advance(now, anchored, maxTicks());
            data.setDirty();
            if (anchored) {
                r.wasAnchored = true;
                // The world stays "crumbling", sound and all, until its time climbs back above the warning.
                if (r.crumbleSent && r.left > crumbleTicks) {
                    r.crumbleSent = false;
                    CollapseSound.stopAll(server, r.dimension);
                }
                continue;
            }
            if (r.left <= 0) {
                due.add(r);
                continue;
            }
            if (r.wasAnchored) {
                // The anchor just stopped paying. Flickering power warns at most once every 10 seconds.
                r.wasAnchored = false;
                if (r.lastUnstableMessage == CollapseData.NEVER || now - r.lastUnstableMessage >= UNSTABLE_MESSAGE_GAP) {
                    r.lastUnstableMessage = now;
                    tellPlayersIn(server, r.dimension, unstable(r.left));
                }
            }
            if (!r.crumbleSent && r.left <= crumbleTicks) {
                r.crumbleSent = true;
                tellPlayersIn(server, r.dimension, crumbling());
                ServerLevel crumblingLevel = level(server, r.dimension);
                if (crumblingLevel != null) {
                    for (ServerPlayer p : crumblingLevel.players()) {
                        CollapseSound.start(p, r.dimension);
                    }
                }
            }
        }
        for (CollapseData.Record r : due) {
            collapse(server, data, r);
        }
    }

    private static void collapse(MinecraftServer server, CollapseData data, CollapseData.Record r) {
        boolean erased = erase(server, level(server, r.dimension), r.dimension);
        r.collapsed = true;
        r.anchor = null;
        data.setDirty();
        MatrioshkaTweaks.LOGGER.info("{} collapsed ({})", r.dimension, erased ? "Reset Charge" : "datapack deleted directly");
    }

    /** Erases a world through the Reset Charge, or deletes its datapack if that can't run. True for the Reset Charge. */
    private static boolean erase(MinecraftServer server, ServerLevel level, ResourceLocation id) {
        boolean erased = false;
        if (level != null) {
            erased = InfinityCompat.isTimebombed(level) || InfinityCompat.eraseWorld(level);
        }
        if (!erased) {
            CollapseFiles.deleteDatapack(server, id);
        }
        return erased;
    }

    // ---- messages ----

    /** "This world is unstable. Collapse in 5 minutes." */
    private static Component unstable(long ticksLeft) {
        return Component.translatable("message.matrioshka_tweaks.unstable", formatDuration(ticksLeft))
            .withStyle(ChatFormatting.LIGHT_PURPLE);
    }

    /** "The air shakes as the void approaches. This reality is crumbling." */
    private static Component crumbling() {
        return Component.translatable("message.matrioshka_tweaks.crumbling").withStyle(ChatFormatting.DARK_RED);
    }

    private static void tellPlayersIn(MinecraftServer server, ResourceLocation id, Component msg) {
        ServerLevel level = level(server, id);
        if (level != null) {
            for (ServerPlayer p : level.players()) {
                p.displayClientMessage(msg, false);
            }
        }
    }

    /**
     * The exact time left, in whole seconds: "5 minutes", "4 minutes 12 seconds", "1 minute 1 second"
     * or "40 seconds". A first entry is exactly the delay, so it reads "5 minutes" by default.
     */
    public static String formatDuration(long ticks) {
        long total = Math.max(0, (ticks + 19) / 20);
        long minutes = total / 60;
        long seconds = total % 60;
        String m = minutes + (minutes == 1 ? " minute" : " minutes");
        String sec = seconds + (seconds == 1 ? " second" : " seconds");
        if (minutes == 0) {
            return sec;
        }
        return seconds == 0 ? m : m + " " + sec;
    }

    /** m:ss for a tick count. */
    public static String formatTicks(long ticks) {
        long seconds = Math.max(0, ticks) / 20;
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }

    // ---- server start ----

    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        if (TweaksConfig.DELETE_REGION_FILES.get()) {
            CollapseFiles.deleteCollapsedRegions(event.getServer());
        }
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        CollapseSound.clear();
        MinecraftServer server = event.getServer();
        CollapseData data = CollapseData.get(server);
        Iterator<CollapseData.Record> it = data.all().iterator();
        boolean permanent = TweaksConfig.PERMANENT_COLLAPSE.get();
        while (it.hasNext()) {
            CollapseData.Record r = it.next();
            ServerLevel recordLevel = level(server, r.dimension);
            if (r.collapsed && recordLevel == null) {
                // Kept for good with collapse.permanent, so the portals know never to open to it.
                if (!permanent) {
                    it.remove();
                    data.setDirty();
                }
                continue;
            }
            if (r.collapsed && permanent && InfinityCompat.isLoaded() && !InfinityCompat.isTimebombed(recordLevel)) {
                MatrioshkaTweaks.LOGGER.warn("{} collapsed for good but loaded again; erasing it again", r.dimension);
                erase(server, recordLevel, r.dimension);
                continue;
            }
            if (!r.collapsed && r.anchor != null) {
                reloadAnchor(server, data, r);
            }
        }
    }

    /** Puts an anchor's chunk tickets back after a restart, or drops the claim if its core is gone. */
    private static void reloadAnchor(MinecraftServer server, CollapseData data, CollapseData.Record r) {
        GlobalPos anchor = r.anchor;
        ServerLevel level = server.getLevel(anchor.dimension());
        if (level == null) {
            data.setAnchor(r, null);
            return;
        }
        int radius = TweaksConfig.CHUNK_RADIUS.get();
        AnchorChunks.set(level, anchor.pos(), radius, true);
        if (!level.getBlockState(anchor.pos()).is(ModRegistry.ANCHOR_CORE.get())) {
            AnchorChunks.set(level, anchor.pos(), radius, false);
            data.setAnchor(r, null);
            MatrioshkaTweaks.LOGGER.warn("Anchor for {} at {} is gone; released its chunks", r.dimension, anchor);
        }
    }
}
