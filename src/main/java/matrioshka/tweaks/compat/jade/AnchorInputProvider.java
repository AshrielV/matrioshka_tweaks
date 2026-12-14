package matrioshka.tweaks.compat.jade;

import matrioshka.tweaks.TweaksConfig;
import matrioshka.tweaks.anchor.AnchorCoreBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.BoxStyle;
import snownee.jade.api.ui.IElementHelper;

/** A Jade bar: FE/t fed into the anchor against the cost it needs each tick. */
public enum AnchorInputProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    INSTANCE;

    private static final ResourceLocation UID = new ResourceLocation("matrioshka_tweaks", "anchor_input");

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (accessor.getBlockEntity() instanceof AnchorCoreBlockEntity core) {
            data.putInt("AnchorInput", core.inputPerTick());
            data.putInt("AnchorCost", TweaksConfig.ANCHOR_COST_PER_TICK.get());
        }
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (!data.contains("AnchorCost")) {
            return;
        }
        long input = data.getInt("AnchorInput");
        long cost = Math.max(1, data.getInt("AnchorCost"));
        float ratio = Math.min(1f, (float) input / cost);
        boolean enough = input >= cost;
        IElementHelper helper = IElementHelper.get();
        Component text = Component.translatable("jade.matrioshka_tweaks.anchor_input", compact(input), compact(cost));
        // Red while short of the cost, green once it's met.
        int light = enough ? 0xFF33AA33 : 0xFFAA0000;
        int dark = enough ? 0xFF1E661E : 0xFF660000;
        tooltip.add(helper.progress(ratio, text, helper.progressStyle().color(light, dark), BoxStyle.DEFAULT, true));
    }

    /** 650000 -> "650k", 1000000 -> "1M", 1250000 -> "1.25M". */
    static String compact(long v) {
        if (v >= 1_000_000) {
            return trim(v / 1_000_000.0) + "M";
        }
        if (v >= 1_000) {
            return trim(v / 1_000.0) + "k";
        }
        return Long.toString(v);
    }

    private static String trim(double d) {
        String s = String.format(java.util.Locale.ROOT, "%.2f", d);
        s = s.replaceAll("0+$", "");
        return s.endsWith(".") ? s.substring(0, s.length() - 1) : s;
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }
}
