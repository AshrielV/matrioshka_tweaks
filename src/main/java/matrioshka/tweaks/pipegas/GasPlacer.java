package matrioshka.tweaks.pipegas;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * Puts a given amount of gas into the world as a ball of gas blocks packed at the gas's highest
 * density. An Adpother gas block has a "density" blockstate: light, medium or heavy, carrying 1, 2
 * or 3 gas units (one unit is one light block, one gas item). The ball is the smallest one that can
 * hold the gas at full density (64 units: 21 heavy blocks and 1 light one, inside a radius of
 * about 1.7 blocks), filled nearest first. Gas only goes into open air, or tops up blocks of the
 * same gas, that it can reach from the start through air or that gas, so it doesn't pass through
 * walls. Only Minecraft's own blockstate calls are used, so nothing of Adpother is copied.
 */
final class GasPlacer {
    /** Largest ball searched (radius 8), far more than any configured amount needs. */
    private static final int MAX_RADIUS_SQUARED = 64;

    private GasPlacer() {}

    /** Places up to units of gas around start; returns the units placed. */
    static int place(ServerLevel level, BlockPos start, Block gas, int units) {
        if (units <= 0) {
            return 0;
        }
        Property<?> density = gas.getStateDefinition().getProperty("density");
        List<BlockState> byUnits = statesByUnits(gas, density);
        int max = byUnits.size();
        int radiusSquared = ballFor((units + max - 1) / max);

        int left = units;
        Set<Long> seen = new HashSet<>();
        PriorityQueue<BlockPos> queue = new PriorityQueue<>(Comparator.comparingInt(p -> (int) p.distSqr(start)));
        if (open(level, start, gas)) {
            queue.add(start);
            seen.add(start.asLong());
        }
        while (!queue.isEmpty() && left > 0) {
            BlockPos pos = queue.poll();
            BlockState here = level.getBlockState(pos);
            int have = here.is(gas) ? unitsIn(here, density) : 0;
            int add = Math.min(max - have, left);
            if (add > 0) {
                level.setBlock(pos, byUnits.get(have + add - 1), Block.UPDATE_ALL);
                left -= add;
            }
            for (Direction d : Direction.values()) {
                BlockPos next = pos.relative(d);
                if (next.distSqr(start) <= radiusSquared && seen.add(next.asLong()) && open(level, next, gas)) {
                    queue.add(next);
                }
            }
        }
        return units - left;
    }

    /** Air, or the same gas, in a loaded spot inside the world. */
    private static boolean open(ServerLevel level, BlockPos pos, Block gas) {
        if (level.isOutsideBuildHeight(pos) || !level.isLoaded(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return state.isAir() || state.is(gas);
    }

    /** Smallest r squared whose ball of block positions holds at least blocks positions. */
    private static int ballFor(int blocks) {
        for (int r2 = 0; r2 < MAX_RADIUS_SQUARED; r2++) {
            if (positionsWithin(r2) >= blocks) {
                return r2;
            }
        }
        return MAX_RADIUS_SQUARED;
    }

    private static int positionsWithin(int r2) {
        int r = (int) Math.floor(Math.sqrt(r2));
        int count = 0;
        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    if (x * x + y * y + z * z <= r2) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    /** Index i holds the state carrying i + 1 units: the density values in order, or just the default state. */
    private static List<BlockState> statesByUnits(Block gas, Property<?> density) {
        List<BlockState> states = new ArrayList<>();
        if (density == null) {
            states.add(gas.defaultBlockState());
            return states;
        }
        for (Object value : density.getPossibleValues()) {
            states.add(with(gas.defaultBlockState(), density, value));
        }
        return states;
    }

    private static int unitsIn(BlockState state, Property<?> density) {
        if (density == null || !state.hasProperty(density)) {
            return 1;
        }
        return new ArrayList<>(density.getPossibleValues()).indexOf(state.getValue(density)) + 1;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static BlockState with(BlockState state, Property property, Object value) {
        return state.setValue(property, (Comparable) value);
    }
}
