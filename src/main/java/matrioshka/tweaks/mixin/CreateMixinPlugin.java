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
 * Applies the Mechanical Drill spill mixin when Create is installed, then logs whether it found
 * the drill's tick method, so a Create update that renames it shows as a warning (drills then
 * don't spill; players still do).
 */
public class CreateMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOGGER = LoggerFactory.getLogger("matrioshka_tweaks");
    private static final String MODID = "create";
    private static final String HANDLER = "matrioshka_tweaks$spill";

    private boolean enabled;

    @Override
    public void onLoad(String mixinPackage) {
        enabled = LoadingModList.get().getModFileById(MODID) != null;
        if (!enabled) {
            LOGGER.info("Create isn't installed; Mechanical Drills don't spill items from Ultimate Stone");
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
            if (!method.name.equals("tick") || !method.desc.equals("()V")) {
                continue;
            }
            for (AbstractInsnNode insn : method.instructions) {
                if (insn instanceof MethodInsnNode call && call.name.contains(HANDLER)) {
                    LOGGER.info("Mechanical Drills now spill Randomium items from Ultimate Stone");
                    return;
                }
            }
        }
        LOGGER.warn("Create's drill tick() wasn't found (an update changed it?); "
            + "Mechanical Drills don't spill items from Ultimate Stone until the mixin is rechecked");
    }
}
