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
 * Applies the Create mixins when Create is installed, then logs whether each found its method,
 * so a Create update that renames one shows as a warning: the Mechanical Drill spill (drills then
 * don't spill; players still do), the open pipe gas release (open pipes then delete liquid gas
 * as Create normally does) and the spout jetpack air fill.
 */
public class CreateMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOGGER = LoggerFactory.getLogger("matrioshka_tweaks");
    private static final String MODID = "create";
    private static final String HANDLER = "matrioshka_tweaks$spill";
    private static final String PIPE_TARGET = "com.simibubi.create.content.fluids.OpenEndedPipe$OpenEndFluidHandler";
    private static final String PIPE_HANDLER = "matrioshka_tweaks$pipeGas";
    private static final String SPOUT_TARGET = "com.simibubi.create.content.fluids.spout.FillingBySpout";

    private boolean enabled;

    @Override
    public void onLoad(String mixinPackage) {
        enabled = LoadingModList.get().getModFileById(MODID) != null;
        if (!enabled) {
            LOGGER.info("Create isn't installed; Mechanical Drills don't spill items from Ultimate Stone and no pipe gas is released");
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
        if (targetClassName.equals(SPOUT_TARGET)) {
            if (calls(targetClass, "getRequiredAmountForItem", "matrioshka_tweaks$airAmount")
                && calls(targetClass, "fillItem", "matrioshka_tweaks$airFill")) {
                LOGGER.info("Spouts now fill jetpacks' air from liquid oxygen");
            } else {
                LOGGER.warn("Create's FillingBySpout methods weren't found (an update changed them?); "
                    + "spouts don't fill jetpacks' air until the mixin is rechecked");
            }
            return;
        }
        if (targetClassName.equals(PIPE_TARGET)) {
            if (calls(targetClass, "fill", PIPE_HANDLER)) {
                LOGGER.info("Open Create pipes now release liquid gas as gas");
            } else {
                LOGGER.warn("Create's open pipe fill() wasn't found (an update changed it?); "
                    + "open pipes delete liquid gas as before until the mixin is rechecked");
            }
            return;
        }
        if (calls(targetClass, "tick", HANDLER)) {
            LOGGER.info("Mechanical Drills now spill Randomium items from Ultimate Stone");
            return;
        }
        LOGGER.warn("Create's drill tick() wasn't found (an update changed it?); "
            + "Mechanical Drills don't spill items from Ultimate Stone until the mixin is rechecked");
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
