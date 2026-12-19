package matrioshka.tweaks.spill;

import java.util.ArrayList;
import java.util.List;
import matrioshka.tweaks.TweaksConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/**
 * Create Mechanical Drills on a spill block. Create's drill skips blocks it can't break, so the
 * drill mixin calls this every server tick for a turning drill; it checks the block in front.
 *
 * The face being drilled is covered by the drill, so items burst out where the drill meets the
 * stone, sideways past the drill head into whichever of the four blocks beside the drill are
 * open. If all four are blocked (a wall of drills), they come out of another open face of the
 * stone instead; with none open, nothing spills.
 */
public final class DrillSpill {
    private DrillSpill() {}

    public static void tick(BlockEntity drill, float rpm, double[] owed) {
        if (rpm == 0 || !(drill.getLevel() instanceof ServerLevel level) || !Spill.active()) {
            return;
        }
        BlockState drillState = drill.getBlockState();
        if (!drillState.hasProperty(BlockStateProperties.FACING)) {
            return;
        }
        Direction facing = drillState.getValue(BlockStateProperties.FACING);
        BlockPos drillPos = drill.getBlockPos();
        BlockPos stonePos = drillPos.relative(facing);
        if (!Spill.isSpillBlock(level.getBlockState(stonePos))) {
            owed[0] = 0;
            return;
        }
        double speed = Math.abs(rpm) * TweaksConfig.SPILL_DRILL_SPEED_PER_RPM.get();
        int count = Spill.itemsThisTick(speed, owed);
        if (count <= 0) {
            return;
        }

        // Beside the drill head: the cells next to the drill, across the drilling axis.
        List<Direction> sides = new ArrayList<>(4);
        for (Direction d : Direction.values()) {
            if (d.getAxis() != facing.getAxis() && isOpen(level, drillPos.relative(d))) {
                sides.add(d);
            }
        }
        if (!sides.isEmpty()) {
            Vec3 face = Vec3.atCenterOf(drillPos).add(Vec3.atLowerCornerOf(facing.getNormal()).scale(0.5));
            for (int i = 0; i < count; i++) {
                Direction side = sides.get(level.random.nextInt(sides.size()));
                Vec3 out = Vec3.atLowerCornerOf(side.getNormal());
                // Just past the drill's side, a little back from the stone, then out and away.
                Vec3 origin = face.add(out.scale(0.65)).subtract(Vec3.atLowerCornerOf(facing.getNormal()).scale(0.2));
                Vec3 dir = out.subtract(Vec3.atLowerCornerOf(facing.getNormal()).scale(0.3)).normalize();
                Spill.fling(level, origin, dir, 1, 0.15);
            }
            return;
        }

        List<Direction> faces = new ArrayList<>(5);
        for (Direction d : Direction.values()) {
            if (d != facing.getOpposite() && isOpen(level, stonePos.relative(d))) {
                faces.add(d);
            }
        }
        for (int i = 0; i < count && !faces.isEmpty(); i++) {
            Spill.flingFromFace(level, stonePos, faces.get(level.random.nextInt(faces.size())), 1);
        }
    }

    private static boolean isOpen(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }
}
