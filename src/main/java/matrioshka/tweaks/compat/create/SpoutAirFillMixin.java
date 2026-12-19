package matrioshka.tweaks.compat.create;

import matrioshka.tweaks.pipegas.SpoutAirFill;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Create's spout asks FillingBySpout how much fluid an item needs and then has it fill the item.
 * For a listed jetpack under liquid oxygen these answer first (see SpoutAirFill), so the jetpack
 * keeps its tags and only its air changes; anything else goes through Create's code unchanged.
 */
@Mixin(targets = "com.simibubi.create.content.fluids.spout.FillingBySpout", remap = false)
public abstract class SpoutAirFillMixin {
    @Inject(
        method = "getRequiredAmountForItem(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraftforge/fluids/FluidStack;)I",
        at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void matrioshka_tweaks$airAmount(Level world, ItemStack stack, FluidStack fluid,
                                                    CallbackInfoReturnable<Integer> cir) {
        int amount = SpoutAirFill.requiredAmount(stack, fluid);
        if (amount != SpoutAirFill.NOT_OURS) {
            cir.setReturnValue(amount);
        }
    }

    @Inject(
        method = "fillItem(Lnet/minecraft/world/level/Level;ILnet/minecraft/world/item/ItemStack;Lnet/minecraftforge/fluids/FluidStack;)Lnet/minecraft/world/item/ItemStack;",
        at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void matrioshka_tweaks$airFill(Level world, int requiredAmount, ItemStack stack, FluidStack fluid,
                                                  CallbackInfoReturnable<ItemStack> cir) {
        ItemStack filled = SpoutAirFill.fill(requiredAmount, stack, fluid);
        if (filled != null) {
            cir.setReturnValue(filled);
        }
    }
}
