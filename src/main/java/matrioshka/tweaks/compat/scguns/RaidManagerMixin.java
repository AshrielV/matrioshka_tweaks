package matrioshka.tweaks.compat.scguns;

import net.minecraft.world.level.storage.DimensionDataStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Scorched Guns 0.5.5 writes every dimension's whole saved-data storage to disk every 100 ticks
 * from RaidManager.tick (level.getDataStorage().save()). DimensionDataStorage keeps its data in a
 * plain HashMap, so a save that iterates it while another thread adds an entry (world generation on
 * C2ME/C3ME worker threads) throws ConcurrentModificationException and stops the server
 * (crash 2026-12-17 17:59:11 UTC). The raid data already calls setDirty(), so the vanilla autosave
 * and the save on shutdown keep it; this drops only the extra save.
 */
@Mixin(targets = "top.ribs.scguns.entity.raid.RaidManager", remap = false)
public abstract class RaidManagerMixin {
    @Redirect(
        method = "tick(Lnet/minecraft/server/level/ServerLevel;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/storage/DimensionDataStorage;m_78151_()V"),
        remap = false
    )
    private void matrioshka_tweaks$skipExtraSave(DimensionDataStorage storage) {
        // Left to the vanilla autosave.
    }
}
