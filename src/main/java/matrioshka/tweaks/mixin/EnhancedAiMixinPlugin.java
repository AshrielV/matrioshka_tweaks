package matrioshka.tweaks.mixin;

import java.util.List;
import java.util.Set;
import net.minecraftforge.fml.loading.LoadingModList;
import net.minecraftforge.fml.loading.moddiscovery.ModFileInfo;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Applies the Enhanced AI animal knockback fix when Enhanced AI is installed, then logs whether it found
 * Enhanced AI's join handler, so an update that renames it shows as a warning instead of a crash.
 * Checked against Enhanced AI 3.3.7.5.
 */
public class EnhancedAiMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOGGER = LoggerFactory.getLogger("matrioshka_tweaks");
    private static final String MODID = "enhancedai";

    private boolean enabled;

    @Override
    public void onLoad(String mixinPackage) {
        ModFileInfo file = LoadingModList.get().getModFileById(MODID);
        enabled = file != null && !file.getMods().isEmpty();
        if (!enabled) {
            LOGGER.info("Enhanced AI isn't installed; its animal knockback fix is off");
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
            if (!method.name.equals("onEntityJoinLevel")) {
                continue;
            }
            for (AbstractInsnNode insn : method.instructions) {
                if (insn instanceof MethodInsnNode call && call.name.contains("matrioshka_tweaks$clearOldKnockback")) {
                    LOGGER.info("Enhanced AI animals now keep one \"Animal knockback\" modifier instead of gaining one per load");
                    return;
                }
            }
        }
        LOGGER.warn("Enhanced AI's AnimalScaredAttack.onEntityJoinLevel wasn't found (an update changed it?); animals may keep stacking \"Animal knockback\" (the attribute trim still cleans them)");
    }
}
