package net.mehvahdjukaar.randomium;

import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Compile-only stand-in for Randomium's main class (1.20-1.32, MIT), with only the method the
 * Ultimate Stone spill calls. Left out of the jar; the real class is used at runtime.
 */
public class Randomium {
    /** A count-1 copy of a random item from Randomium ore's loot pool (fills the pool first if empty). */
    public static ItemStack getRandomItem(Level level, RandomSource random) {
        throw new AssertionError("stub");
    }
}
