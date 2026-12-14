package matrioshka.tweaks.anchor;

import java.util.ArrayList;
import java.util.List;
import matrioshka.tweaks.MatrioshkaTweaks;
import matrioshka.tweaks.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.common.world.ForgeChunkManager;

/** The anchor core's force-loaded area, kept across restarts by Forge's chunk manager. */
public final class AnchorChunks {
    private AnchorChunks() {}

    public static void set(ServerLevel level, BlockPos owner, int radius, boolean add) {
        ChunkPos centre = new ChunkPos(owner);
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                ForgeChunkManager.forceChunk(level, MatrioshkaTweaks.MODID, owner,
                    centre.x + dx, centre.z + dz, add, true);
            }
        }
    }

    /** On world load: drop tickets whose owner is no longer an anchor core. */
    public static void validate(ServerLevel level, ForgeChunkManager.TicketHelper helper) {
        List<BlockPos> stale = new ArrayList<>();
        for (BlockPos owner : helper.getBlockTickets().keySet()) {
            if (!level.getBlockState(owner).is(ModRegistry.ANCHOR_CORE.get())) {
                stale.add(owner);
            }
        }
        for (BlockPos owner : stale) {
            MatrioshkaTweaks.LOGGER.info("Releasing anchor chunk tickets at {} in {}: no core there", owner, level.dimension().location());
            helper.removeAllTickets(owner);
        }
    }
}
