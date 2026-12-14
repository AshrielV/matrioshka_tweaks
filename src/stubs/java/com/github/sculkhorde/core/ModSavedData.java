package com.github.sculkhorde.core;

import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Compile-only stand-in for Sculk Horde 1.20.1-0.12.7's class of the same name. It holds just
 * the members BeeNestActivitySystemMixin calls, with the same descriptors. The jar task leaves
 * it out, so the real class is the one used at runtime.
 */
public class ModSavedData {
    public ArrayList<BeeNestEntry> getBeeNestEntries() {
        throw new AssertionError("stub");
    }

    public static class BeeNestEntry {
        public ServerLevel getDimension() {
            throw new AssertionError("stub");
        }

        public BlockPos getPosition() {
            throw new AssertionError("stub");
        }
    }
}
