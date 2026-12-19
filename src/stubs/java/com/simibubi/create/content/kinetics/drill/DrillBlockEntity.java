package com.simibubi.create.content.kinetics.drill;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Compile-only stand-in for Create's Mechanical Drill block entity (6.0.8), used only for an
 * instanceof check. (The real class extends BlockBreakingKineticBlockEntity, which extends
 * KineticBlockEntity.) Left out of the jar; the real class is used at runtime.
 */
public abstract class DrillBlockEntity extends KineticBlockEntity {
    public DrillBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }
}
