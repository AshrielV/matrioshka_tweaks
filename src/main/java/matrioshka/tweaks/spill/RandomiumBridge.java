package matrioshka.tweaks.spill;

import net.mehvahdjukaar.randomium.Randomium;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/**
 * The one call into Randomium, kept in its own class so Randomium's classes load only when it is
 * installed. Randomium.getRandomItem picks from the same list Randomium ore drops from, built
 * with its blacklist tag (randomium:blacklist), its whitelist mode, its mod blacklist and its dev
 * item filter, and returns a fresh stack of one.
 */
final class RandomiumBridge {
    private RandomiumBridge() {}

    static ItemStack randomItem(ServerLevel level, RandomSource random) {
        return Randomium.getRandomItem(level, random);
    }
}
