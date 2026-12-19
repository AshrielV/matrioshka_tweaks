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
 * Applies the Fusion Reactor fuel mixin when Create: Overdrive is installed. Overdrive's jars all
 * report version 1.20.1_1.0.0, so there is no version to check; instead, after applying, this logs
 * whether the fuel call was actually found, so an update that moves it shows up as a warning in
 * the log instead of a crash (the reactor then burns Overdrive's full rate).
 */
public class OverdriveMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOGGER = LoggerFactory.getLogger("matrioshka_tweaks");
    private static final String MODID = "create_overdrive";
    private static final String HANDLER = "matrioshka_tweaks$scaledFuel";

    private boolean enabled;

    @Override
    public void onLoad(String mixinPackage) {
        enabled = LoadingModList.get().getModFileById(MODID) != null;
        if (!enabled) {
            LOGGER.info("Create: Overdrive isn't installed; the Fusion Reactor fuel change is off");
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
                    LOGGER.info("Create: Overdrive Fusion Reactor fuel use now follows overdrive.fusionFuelMultiplier");
                    return;
                }
            }
        }
        LOGGER.warn("Create: Overdrive's Fusion Reactor fuel call wasn't found (an update changed it?); "
            + "reactors burn Overdrive's full rate until the mixin is rechecked");
    }
}
