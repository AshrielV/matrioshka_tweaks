package matrioshka.tweaks.spill;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Players mining a spill block. An unbreakable block never finishes breaking, so the client
 * sends "start mining" when the player starts and "abort" when they let go or look away, and in
 * between swings the arm every tick. Mining counts while the server has seen the start and no
 * abort, the player is still swinging and still looking at that block within reach, and they
 * are in survival or adventure mode where they may break blocks.
 */
public final class PlayerSpill {
    private static final class Mining {
        final ResourceKey<Level> dimension;
        final BlockPos pos;
        Direction face;
        final double[] owed = new double[1];

        Mining(ResourceKey<Level> dimension, BlockPos pos, Direction face) {
            this.dimension = dimension;
            this.pos = pos;
            this.face = face;
        }
    }

    private static final Map<UUID, Mining> MINING = new HashMap<>();

    private PlayerSpill() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        PlayerInteractEvent.LeftClickBlock.Action action = event.getAction();
        if (action == PlayerInteractEvent.LeftClickBlock.Action.START) {
            if (event.isCanceled() || !Spill.active()
                || !Spill.isSpillBlock(player.level().getBlockState(event.getPos()))) {
                MINING.remove(player.getUUID());
                return;
            }
            Direction face = event.getFace() != null ? event.getFace() : Direction.UP;
            MINING.put(player.getUUID(), new Mining(player.level().dimension(), event.getPos().immutable(), face));
        } else if (action == PlayerInteractEvent.LeftClickBlock.Action.ABORT
            || action == PlayerInteractEvent.LeftClickBlock.Action.STOP) {
            MINING.remove(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        MINING.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || MINING.isEmpty()) {
            return;
        }
        if (!Spill.active()) {
            MINING.clear();
            return;
        }
        MinecraftServer server = event.getServer();
        Iterator<Map.Entry<UUID, Mining>> it = MINING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Mining> entry = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            Mining mining = entry.getValue();
            if (player == null || !stillMining(player, mining)) {
                it.remove();
                continue;
            }
            ServerLevel level = player.serverLevel();
            double speed = player.getDigSpeed(Spill.speedReference(), mining.pos);
            int count = Spill.itemsThisTick(speed, mining.owed);
            Spill.flingFromFace(level, mining.pos, mining.face, count);
        }
    }

    private static boolean stillMining(ServerPlayer player, Mining mining) {
        if (!player.isAlive() || player.isSpectator() || player.isCreative()) {
            return false;
        }
        if (player.level().dimension() != mining.dimension) {
            return false;
        }
        ServerLevel level = player.serverLevel();
        if (!level.isLoaded(mining.pos) || !Spill.isSpillBlock(level.getBlockState(mining.pos))) {
            return false;
        }
        if (player.blockActionRestricted(level, mining.pos, player.gameMode.getGameModeForPlayer())
            || !level.mayInteract(player, mining.pos)) {
            return false;
        }
        // The client swings every tick while the attack key is held on a block.
        if (!player.swinging) {
            return false;
        }
        HitResult hit = player.pick(player.getBlockReach() + 0.5, 1.0f, false);
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK
            || !blockHit.getBlockPos().equals(mining.pos)) {
            return false;
        }
        mining.face = blockHit.getDirection();
        return true;
    }
}
