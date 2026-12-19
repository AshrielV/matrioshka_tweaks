package matrioshka.tweaks.pipegas;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fml.ModList;

/**
 * Puts gas into the world in front of an open pipe end. An Adpother gas goes through Adpother
 * (see AdpotherBridge): one unit is one gas block's worth, the light gas block a vacuum bag
 * collects as one gas item. Any other block listed in pipeGas.fluids is simply placed into the
 * nearest empty air, out along the spray and then upward.
 */
final class GasRelease {
    private static final int REACH = 4;
    private static Boolean adpother;

    private GasRelease() {}

    /** True for an Adpother gas block (gas can collect in front of an open end without blocking it). */
    static boolean isGasBlock(Block block) {
        return adpotherLoaded() && AdpotherBridge.isGas(block);
    }

    /** True for an Adpother gas that its own config allows in this dimension. */
    static boolean allowedIn(ServerLevel level, Block block) {
        return isGasBlock(block) && AdpotherBridge.allowedIn(level, block);
    }

    private static boolean adpotherLoaded() {
        if (adpother == null) {
            adpother = ModList.get().isLoaded("adpother");
        }
        return adpother;
    }

    static int release(ServerLevel level, BlockPos start, Direction out, Block gas, int blocks) {
        if (isGasBlock(gas)) {
            return AdpotherBridge.release(level, start, gas, blocks);
        }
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
