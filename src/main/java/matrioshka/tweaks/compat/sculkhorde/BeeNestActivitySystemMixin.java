package matrioshka.tweaks.compat.sculkhorde;

import com.github.sculkhorde.core.ModSavedData;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Opens and closes only nests whose chunk is loaded. Filtering the list, rather than
 * skipping nests one by one, keeps unloaded nests out of the 20-open-nests count.
 * Moved unchanged from sculkhordeunloadedfix 1.0.0, except that the target is named by string.
 */
@Mixin(targets = "com.github.sculkhorde.systems.BeeNestActivitySystem", remap = false)
public abstract class BeeNestActivitySystemMixin {
    @Redirect(
        method = {"serverTick()V", "enableAllHives()V"},
        at = @At(value = "INVOKE", target = "Lcom/github/sculkhorde/core/ModSavedData;getBeeNestEntries()Ljava/util/ArrayList;"),
        require = 2,
        remap = false
    )
    private ArrayList<ModSavedData.BeeNestEntry> matrioshka_tweaks$onlyLoaded(ModSavedData data) {
        ArrayList<ModSavedData.BeeNestEntry> loaded = new ArrayList<>();
        for (ModSavedData.BeeNestEntry entry : data.getBeeNestEntries()) {
            ServerLevel level = entry.getDimension();
            BlockPos pos = entry.getPosition();
            if (level != null && pos != null && level.isLoaded(pos)) {
                loaded.add(entry);
            }
        }
        return loaded;
    }
}
