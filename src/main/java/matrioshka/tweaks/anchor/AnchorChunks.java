package matrioshka.tweaks.anchor;

import matrioshka.tweaks.MatrioshkaTweaks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.common.world.ForgeChunkManager;

/**
 * The anchor core's force-loaded area. Tickets are put back on every server start from the
 * anchor positions in the collapse data, so an anchor keeps working after a restart even if no
 * player loads its chunk.
 */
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

}
