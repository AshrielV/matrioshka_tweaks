package com.simibubi.create.content.kinetics.base;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Compile-only stand-in for Create's KineticBlockEntity (6.0.8), with only the method the drill
 * spill mixin calls. Left out of the jar; the real class is used at runtime.
 */
public abstract class KineticBlockEntity extends BlockEntity {
    public KineticBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** Signed RPM. */
    public float getSpeed() {
        throw new AssertionError("stub");
    }
}
