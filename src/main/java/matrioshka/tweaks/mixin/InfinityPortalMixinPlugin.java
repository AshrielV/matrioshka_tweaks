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
 * Applies the Infinite Dimensions portal mixins when Infinite Dimensions is installed, then logs
 * whether each found its method, so an update that renames one shows as a warning in the log
 * instead of a crash. Checked against Infinite Dimensions 2.7.3+1.20.1.
 */
public class InfinityPortalMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOGGER = LoggerFactory.getLogger("matrioshka_tweaks");
    private static final String MODID = "infinity";
    private static final String BLOCK_ENTITY = "net.codexarchonic.infinity.block.entity.InfinityPortalBlockEntity";

    private boolean enabled;

    @Override
    public void onLoad(String mixinPackage) {
        enabled = LoadingModList.get().getModFileById(MODID) != null;
        if (!enabled) {
            LOGGER.info("Infinite Dimensions isn't installed; the portal key and permanent collapse rules are off");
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
        if (targetClassName.equals(BLOCK_ENTITY)) {
            report(calls(targetClass, "setOpen", "matrioshka_tweaks$filterOpen"),
                "Infinite Dimensions portals now need a key for every opening and never open to a collapsed world",
                "Infinite Dimensions' portal setOpen() wasn't found (an update changed it?); books and walking in can open portals without a key, and portals can open to collapsed worlds");
            return;
        }
        report(calls(targetClass, "m_6227_", "matrioshka_tweaks$keyUse"),
            "Portal keys used on a portal to a collapsed world are turned away",
            "Infinite Dimensions' portal use() wasn't found (an update changed it?); a key used on a portal to a collapsed world can make it again");
        report(calls(targetClass, "m_7892_", "matrioshka_tweaks$keyItem"),
            "Portal keys thrown at a portal to a collapsed world bounce back",
            "Infinite Dimensions' portal entityInside() wasn't found (an update changed it?); a key thrown at a portal to a collapsed world can make it again");
    }

    private static void report(boolean found, String ok, String missing) {
        if (found) {
            LOGGER.info(ok);
        } else {
            LOGGER.warn(missing);
        }
    }

    private static boolean calls(ClassNode targetClass, String methodName, String handler) {
        for (MethodNode method : targetClass.methods) {
            if (!method.name.equals(methodName)) {
                continue;
            }
            for (AbstractInsnNode insn : method.instructions) {
                if (insn instanceof MethodInsnNode call && call.name.contains(handler)) {
                    return true;
                }
            }
        }
        return false;
    }
}
