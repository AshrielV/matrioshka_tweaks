package matrioshka.tweaks.collapse;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import matrioshka.tweaks.ModRegistry;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;

/**
 * The collapse sound. It starts for each player in a world at the crumbling warning and runs on
 * through the Reset Charge damage. It is stopped for a player who leaves that world, dies, or
 * logs out, and for everyone inside if an anchor saves the world first.
 *
 * <p>The clip is stereo, so clients play it at full volume wherever the player stands, like music.
 */
final class CollapseSound {
    private static final SoundSource SOURCE = SoundSource.MASTER;

    /** Who is hearing it, and for which world. Not saved: a restart ends every sound anyway. */
    private static final Map<UUID, ResourceLocation> LISTENERS = new HashMap<>();

    private CollapseSound() {}

    static void start(ServerPlayer player, ResourceLocation dimension) {
        if (dimension.equals(LISTENERS.get(player.getUUID()))) {
            return;
        }
        player.connection.send(new ClientboundSoundPacket(ModRegistry.COLLAPSE_SOUND.getHolder().orElseThrow(),
            SOURCE, player.getX(), player.getY(), player.getZ(), 1.0F, 1.0F, player.getRandom().nextLong()));
        LISTENERS.put(player.getUUID(), dimension);
    }

    /** Stops it for this player unless they are still in the world it is playing for. */
    static void stopUnlessIn(ServerPlayer player, ResourceLocation current) {
        ResourceLocation playingFor = LISTENERS.get(player.getUUID());
        if (playingFor != null && !playingFor.equals(current)) {
            stop(player);
        }
    }

    static void stop(ServerPlayer player) {
        if (LISTENERS.remove(player.getUUID()) != null) {
            player.connection.send(new ClientboundStopSoundPacket(ModRegistry.COLLAPSE_SOUND_ID, SOURCE));
        }
    }

    /** An anchor saved this world: stop it for everyone hearing it for that world. */
    static void stopAll(MinecraftServer server, ResourceLocation dimension) {
        Iterator<Map.Entry<UUID, ResourceLocation>> it = LISTENERS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, ResourceLocation> e = it.next();
            if (e.getValue().equals(dimension)) {
                it.remove();
                ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
                if (p != null) {
                    p.connection.send(new ClientboundStopSoundPacket(ModRegistry.COLLAPSE_SOUND_ID, SOURCE));
                }
            }
        }
    }

    static void forget(UUID player) {
        LISTENERS.remove(player);
    }

    static void clear() {
        LISTENERS.clear();
    }
}
