package com.simibubi.create.content.fluids;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Compile-only stand-in for Create's open pipe end (6.0.8), with the three public getters the
 * pipe gas mixin calls. (The real class extends FlowSource.) Left out of the jar; the real class
 * is used at runtime.
 */
public class OpenEndedPipe {
    public Level getWorld() {
        throw new AssertionError("stub");
    }

    /** The pipe block that has the open end. */
    public BlockPos getPos() {
        throw new AssertionError("stub");
    }

    /** The block in front of the open end, where Create would place the fluid. */
    public BlockPos getOutputPos() {
        throw new AssertionError("stub");
    }
}
