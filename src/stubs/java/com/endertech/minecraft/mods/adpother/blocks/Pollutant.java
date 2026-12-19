package com.endertech.minecraft.mods.adpother.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;

/**
 * Compile-only stand-in for Adpother's gas block base class (8.1.54.0), declaring only the three
 * methods the pipe gas release calls. (The real class is generic and extends EnderCore's
 * ForgeBlock, which extends Block; the erased signatures match.) Adpother is "All rights
 * reserved", so nothing of it is copied: this file is only the signatures. Left out of the jar;
 * the real class is used at runtime.
 */
public abstract class Pollutant extends Block {
    private Pollutant(Properties properties) {
        super(properties);
    }

    /** False in a dimension the pollutant's own config leaves it out of. */
    public boolean inAllowableDimension(ServerLevel level) {
        throw new AssertionError("stub");
    }

    /** Adds up to amount units of this gas to moving gas entities at pos (spawning one if needed); returns units added. */
    public int pumpEntitiesAt(LevelAccessor level, BlockPos pos, int amount) {
        throw new AssertionError("stub");
    }

    /** Puts up to amount units of this gas into gas blocks at and around pos; returns units placed. */
    public int generateAt(WorldGenLevel level, BlockPos pos, int amount, int spread) {
        throw new AssertionError("stub");
    }
}
