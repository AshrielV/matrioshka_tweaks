package net.codexarchonic.infinity.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Compile-only stand-in for Infinite Dimensions' portal block entity (2.7.3+1.20.1), with only the
 * three methods the portal mixins call. (The real class extends SpecialBlockEntity, which extends
 * BlockEntity.) Left out of the jar; the real class is used at runtime.
 */
public abstract class InfinityPortalBlockEntity extends BlockEntity {
    public InfinityPortalBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public abstract ResourceLocation getDimension();

    public abstract boolean isOpen();

    public abstract void setOpen(boolean open);
}
