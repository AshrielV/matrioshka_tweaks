package matrioshka.tweaks.pipegas;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Puts gas blocks into the world in front of an open pipe end.
 *
 * PROVISIONAL: places the gas block's default state into the nearest empty air, starting at the
 * open end and moving out along the spray and then upward. To be replaced by Adpother's own
 * emission call once its jar has been read, so chunk pollution, dimension lists and its escape
 * search apply.
 */
final class GasRelease {
    private static final int REACH = 4;

    private GasRelease() {}

    static int release(ServerLevel level, BlockPos start, Direction out, Block gas, int blocks) {
        BlockState state = gas.defaultBlockState();
        int placed = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int along = 0; along < REACH && placed < blocks; along++) {
            for (int up = 0; up < REACH && placed < blocks; up++) {
                pos.set(start).move(out, along).move(Direction.UP, up);
                if (level.isLoaded(pos) && level.getBlockState(pos).isAir()) {
                    level.setBlock(pos, state, Block.UPDATE_ALL);
                    placed++;
                }
            }
        }
        return placed;
    }
}
