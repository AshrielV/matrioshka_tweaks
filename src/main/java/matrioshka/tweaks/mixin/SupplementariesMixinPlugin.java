package matrioshka.tweaks.mixin;

import java.util.List;
import java.util.Set;
import net.minecraftforge.fml.loading.LoadingModList;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Applies the Supplementaries faucet mixin when Supplementaries is installed, then logs whether it
 * found its method, so an update that renames it shows as a warning (faucets on liquid gas tanks
 * then do nothing again). Checked against Supplementaries 1.20-3.1.45.
 */
public class SupplementariesMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOGGER = LoggerFactory.getLogger("matrioshka_tweaks");
    private static final String MODID = "supplementaries";
    private static final String FAUCET_HANDLER = "matrioshka_tweaks$pourGas";

    private boolean enabled;

    @Override
    public void onLoad(String mixinPackage) {
        enabled = LoadingModList.get().getModFileById(MODID) != null;
        if (!enabled) {
            LOGGER.info("Supplementaries isn't installed; no faucet gas");
        }
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return enabled;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        for (MethodNode method : targetClass.methods) {
            if (!method.name.equals("tryExtract")) {
                continue;
            }
            for (AbstractInsnNode insn : method.instructions) {
                if (insn instanceof MethodInsnNode call && call.name.contains(FAUCET_HANDLER)) {
                    LOGGER.info("Supplementaries faucets on liquid gas tanks now pour gas");
                    return;
                }
            }
        }
        LOGGER.warn("Supplementaries' faucet tryExtract() wasn't found (an update changed it?); "
            + "faucets on liquid gas tanks do nothing until the mixin is rechecked");
    }
}
