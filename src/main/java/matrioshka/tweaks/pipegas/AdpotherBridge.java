package matrioshka.tweaks.pipegas;

import com.endertech.minecraft.mods.adpother.blocks.Pollutant;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;

/**
 * The calls into Adpother, kept in their own class so its classes load only when it is installed.
 * Releases gas the way Adpother releases gas from its own entity sources (a dying mob, a dropped
 * torch): skipped where the gas's dimension lists leave it out, then into moving gas entities at
 * the spot while that spot is entity-ticking, and whatever is left into gas blocks around it.
 * Checked against Adpother 8.1.54.0.
 */
final class AdpotherBridge {
    private AdpotherBridge() {}

    static boolean isGas(Block block) {
        return block instanceof Pollutant;
    }

    /** False in a dimension the gas's own Adpother config leaves it out of. */
    static boolean allowedIn(ServerLevel level, Block block) {
        return ((Pollutant) block).inAllowableDimension(level);
    }

    /** Releases units of gas at pos; returns how many units Adpother took. */
    static int release(ServerLevel level, BlockPos pos, Block block, int units) {
        Pollutant gas = (Pollutant) block;
        if (!gas.inAllowableDimension(level)) {
            return 0;
        }
        int left = units;
        if (level.isPositionEntityTicking(pos)) {
            left -= gas.pumpEntitiesAt(level, pos, left);
        }
        // 1 is what Adpother itself passes for its entity sources.
        if (left > 0 && level.isAreaLoaded(pos, 1)) {
            left -= gas.generateAt(level, pos, left, 1);
        }
        return units - Math.max(left, 0);
    }
}
