package com.simibubi.create.content.equipment.armor;

import net.minecraft.world.item.ItemStack;

/**
 * Compile-only stand-in for Create's backtank helper (6.0.8), with the one method the spout air
 * fill calls. Left out of the jar; the real class is used at runtime.
 */
public class BacktankUtil {
    /** Most air the item holds: Create's airInBacktank plus enchantedBacktankCapacity per Capacity level. */
    public static int maxAir(ItemStack backtank) {
        throw new AssertionError("stub");
    }
}
