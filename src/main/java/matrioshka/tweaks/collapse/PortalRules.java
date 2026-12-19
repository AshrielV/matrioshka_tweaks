package matrioshka.tweaks.collapse;

import matrioshka.tweaks.MatrioshkaTweaks;
import matrioshka.tweaks.TweaksConfig;
import matrioshka.tweaks.compat.infinity.InfinityCompat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * What the Infinite Dimensions portal mixins ask before a portal opens. Infinite Dimensions
 * 2.7.3 identifies a world only by its id, {@code infinity:generated_<n>}, which it works out from
 * the text of the book (or the destination of a Transfinite Key, or a ComputerCraft page) thrown
 * into the portal, so the same book always names the same world. A portal opens in three ways:
 * <ul>
 *   <li><b>With a key</b>: right-clicking it with the portal key, or throwing the key in. Both go
 *       through {@code PortalCreator.open}, which first adds the world (making it again from its
 *       id if it isn't loaded) and then opens every portal block. The key is used up.</li>
 *   <li><b>A book naming a world that exists</b>: {@code PortalCreator.modifyOnInitialCollision}
 *       points the portal at the world and opens it at once, with no key.</li>
 *   <li><b>Reopening by itself</b>: {@code InfinityPortal.tryUpdateOpenStatus} flips a portal to
 *       match whether its world is loaded. It runs when something walks in and when a key touches
 *       the portal, so a closed portal to a loaded world opened without using the key.</li>
 * </ul>
 * With {@code portal.keyOnEveryOpen}, the last two can't open a portal to a collapsible world, so
 * only a key does. With {@code collapse.permanent}, nothing opens a portal to a collapsed world, and
 * a key at such a portal is turned away before Infinite Dimensions can make the world again.
 * Portals Infinite Dimensions makes on the far side for the way back, and portals to worlds that
 * don't collapse, are left alone.
 */
public final class PortalRules {
    private static final String CREATOR = "net.codexarchonic.infinity.util.teleport.PortalCreator";
    private static final String PORTAL = "net.codexarchonic.infinity.util.teleport.InfinityPortal";
    private static final StackWalker WALKER = StackWalker.getInstance();
    /** Tag on a thrown key already turned away from a collapsed world, so its player is told once. */
    private static final String TURNED_AWAY = "matrioshka_tweaks:turned_away";

    /** The last notice sent, so the many portal blocks of one portal give one message. */
    private static ResourceKey<Level> lastNoticeLevel;
    private static long lastNoticeTime = Long.MIN_VALUE;

    private PortalRules() {}

    private static boolean active() {
        return InfinityCompat.isLoaded();
    }

    /** True if this world collapsed and may never open again. */
    public static boolean isCollapsedForGood(MinecraftServer server, ResourceLocation dimension) {
        if (server == null || dimension == null || !TweaksConfig.PERMANENT_COLLAPSE.get()) {
            return false;
        }
        CollapseData.Record record = CollapseData.get(server).get(dimension);
        return record != null && record.collapsed;
    }

    /**
     * Called with the value a portal block's {@code setOpen} is about to store. Returns false to
     * keep the portal closed instead.
     */
    public static boolean filterOpen(BlockEntity portal, ResourceLocation dimension, boolean open) {
        if (!open || !active() || dimension == null || !TweaksConfig.isCollapsible(dimension)) {
            return open;
        }
        if (!(portal.getLevel() instanceof ServerLevel level)) {
            return open;
        }
        MinecraftServer server = level.getServer();
        if (isCollapsedForGood(server, dimension)) {
            notifyNearest(level, portal.getBlockPos(), collapsedMessage());
            return false;
        }
        if (!TweaksConfig.KEY_ON_EVERY_OPEN.get()) {
            return open;
        }
        Path path = openPath();
        if (path == Path.BOOK || path == Path.FLIP) {
            Item key = InfinityCompat.portalKey();
            if (key == null) {
                // No key is configured, so Infinite Dimensions opens portals without one anyway.
                return open;
            }
            // A flip comes from something walking in (Infinite Dimensions then says the portal is
            // closed and names the key) or from a key touching the portal (which then opens it,
            // using the key), so only a book gets a message here.
            if (path == Path.BOOK) {
                notifyNearest(level, portal.getBlockPos(), needsKeyMessage(key));
            }
            return false;
        }
        return open;
    }

    private enum Path { KEY, BOOK, FLIP, OTHER }

    /**
     * Which Infinite Dimensions call this setOpen(true) comes from: {@code PortalCreator.open},
     * the path every key takes; {@code modifyOnInitialCollision}, a book naming a loaded world;
     * or {@code tryUpdateOpenStatus}, the status flip. The innermost match wins. Anything else
     * (the far side's way-back portal, portals Infinite Dimensions places itself) is OTHER.
     */
    private static Path openPath() {
        return WALKER.walk(frames -> frames
            .map(PortalRules::pathOf)
            .filter(p -> p != Path.OTHER)
            .findFirst()
            .orElse(Path.OTHER));
    }

    private static Path pathOf(StackWalker.StackFrame f) {
        String cls = f.getClassName();
        String method = f.getMethodName();
        if (cls.equals(CREATOR)) {
            if (method.equals("open")) {
                return Path.KEY;
            }
            if (method.equals("modifyOnInitialCollision")) {
                return Path.BOOK;
            }
        } else if (cls.equals(PORTAL) && method.equals("tryUpdateOpenStatus")) {
            return Path.FLIP;
        }
        return Path.OTHER;
    }

    /**
     * Right-click on a portal block. Returns true to stop Infinite Dimensions handling it, so a
     * key held against a portal to a collapsed world isn't used and the world isn't made again.
     */
    public static boolean stopKeyUse(Level level, BlockPos pos, Player player, ResourceLocation dimension) {
        if (!active() || !(level instanceof ServerLevel serverLevel) || !isCollapsedForGood(serverLevel.getServer(), dimension)) {
            return false;
        }
        Item key = InfinityCompat.portalKey();
        ItemStack held = player.getMainHandItem();
        if (key != null && held.is(key)) {
            player.displayClientMessage(collapsedMessage(), false);
        }
        return true;
    }

    /**
     * An item inside a portal block. Returns true to stop Infinite Dimensions handling it, for a
     * portal key thrown at a portal to a collapsed world: the key bounces back out, unused.
     */
    public static boolean stopKeyItem(Level level, BlockPos pos, ItemEntity item, ResourceLocation dimension) {
        if (!active() || !(level instanceof ServerLevel serverLevel)) {
            return false;
        }
        Item key = InfinityCompat.portalKey();
        if (key == null || !item.getItem().is(key) || !isCollapsedForGood(serverLevel.getServer(), dimension)) {
            return false;
        }
        if (!item.getPersistentData().getBoolean(TURNED_AWAY)) {
            item.getPersistentData().putBoolean(TURNED_AWAY, true);
            item.setDeltaMovement(item.getDeltaMovement().scale(-1.0));
            notifyNearest(serverLevel, pos, collapsedMessage());
            MatrioshkaTweaks.LOGGER.debug("Turned a portal key away from collapsed {} at {}", dimension, pos);
        }
        return true;
    }

    /** "This world has collapsed. It can never be reopened." */
    private static Component collapsedMessage() {
        return Component.translatable("message.matrioshka_tweaks.collapsed_for_good").withStyle(ChatFormatting.DARK_RED);
    }

    /** "This portal has changed. Use a new key (Unleashed Dimensional Pearl) to open it." */
    private static Component needsKeyMessage(Item key) {
        return Component.translatable("message.matrioshka_tweaks.portal_needs_key", key.getDescription())
            .withStyle(ChatFormatting.LIGHT_PURPLE);
    }

    /**
     * Tells the player nearest the portal (within 5 blocks, as Infinite Dimensions picks who
     * opened a portal), once per tick per world however many portal blocks change.
     */
    private static void notifyNearest(ServerLevel level, BlockPos pos, Component msg) {
        long now = level.getGameTime();
        if (level.dimension().equals(lastNoticeLevel) && now == lastNoticeTime) {
            return;
        }
        lastNoticeLevel = level.dimension();
        lastNoticeTime = now;
        Player player = level.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 5.0, false);
        if (player != null) {
            player.displayClientMessage(msg, false);
        }
    }
}
