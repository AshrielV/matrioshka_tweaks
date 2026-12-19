package matrioshka.tweaks.pipegas;

import com.simibubi.create.content.equipment.armor.BacktankUtil;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import matrioshka.tweaks.TweaksConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * A Create spout pouring spoutAirFill.mb (1000) mB of spoutAirFill.fluid (liquid oxygen) onto a
 * listed jetpack fills its air to full at once, whatever its capacity: Create's own maximum for
 * that item (BacktankUtil.maxAir, so the Capacity enchantment counts). Only the Air tag changes:
 * the rest of the item's data (enchantments, Apotheosis sockets and gems, name, damage, anything
 * else in its tags or capabilities) is copied over as it was. A full jetpack is passed over, as Create passes over
 * a full bucket. A Create filling recipe can't do this itself, because its output is a fixed item
 * that would wipe the jetpack's tags; the pack's KubeJS recipe of the same shape is there so EMI
 * shows it, and this answers the spout before that recipe is looked at.
 */
public final class SpoutAirFill {
    /** Returned by requiredAmount when the spout's own code should answer. */
    public static final int NOT_OURS = Integer.MIN_VALUE;

    private static List<? extends String> cachedSource;
    private static Set<Item> cachedItems = Set.of();

    private SpoutAirFill() {}

    /** mB needed, -1 to pass a full jetpack over, or NOT_OURS. */
    public static int requiredAmount(ItemStack stack, FluidStack fluid) {
        if (!ours(stack, fluid)) {
            return NOT_OURS;
        }
        return air(stack) >= BacktankUtil.maxAir(stack) ? -1 : TweaksConfig.SPOUT_AIR_MB.get();
    }

    /** The filled jetpack, or null if the spout's own code should answer. */
    public static ItemStack fill(int requiredAmount, ItemStack stack, FluidStack fluid) {
        if (!ours(stack, fluid)) {
            return null;
        }
        // copyWithCount copies the whole stack: every tag and the capability data.
        ItemStack filled = stack.copyWithCount(1);
        filled.getOrCreateTag().putFloat("Air", BacktankUtil.maxAir(filled));
        fluid.shrink(requiredAmount);
        stack.shrink(1);
        return filled;
    }

    private static float air(ItemStack stack) {
        return stack.getTag() == null ? 0 : stack.getTag().getFloat("Air");
    }

    private static boolean ours(ItemStack stack, FluidStack fluid) {
        if (stack.isEmpty() || fluid == null || fluid.isEmpty() || !TweaksConfig.SPEC.isLoaded()
            || !TweaksConfig.SPOUT_AIR_ENABLED.get()
            || !items().contains(stack.getItem())) {
            return false;
        }
        ResourceLocation id = ForgeRegistries.FLUIDS.getKey(fluid.getFluid());
        return id != null && id.toString().equals(TweaksConfig.SPOUT_AIR_FLUID.get());
    }

    private static Set<Item> items() {
        List<? extends String> source = TweaksConfig.SPOUT_AIR_ITEMS.get();
        if (source != cachedSource) {
            Set<Item> items = new HashSet<>();
            for (String entry : source) {
                ResourceLocation id = ResourceLocation.tryParse(entry);
                if (id != null && ForgeRegistries.ITEMS.containsKey(id)) {
                    items.add(ForgeRegistries.ITEMS.getValue(id));
                }
            }
            cachedItems = items;
            cachedSource = source;
        }
        return cachedItems;
    }
}
