package matrioshka.tweaks.mixin;

import java.util.List;
import java.util.Set;
import net.minecraftforge.fml.loading.LoadingModList;
import net.minecraftforge.fml.loading.moddiscovery.ModFileInfo;
import org.apache.maven.artifact.versioning.ArtifactVersion;
import org.apache.maven.artifact.versioning.InvalidVersionSpecificationException;
import org.apache.maven.artifact.versioning.VersionRange;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Applies the Sculk Horde lag-fix mixins only to the build they were checked against.
 * sculkhordeunloadedfix 1.0.0 required that version outright, so a Sculk Horde update stopped
 * the server. Here an update only turns the fix off, with a warning in the log.
 */
public class SculkHordeMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOGGER = LoggerFactory.getLogger("matrioshka_tweaks");
    private static final String MODID = "sculkhorde";
    private static final String CHECKED_RANGE = "[1.20.1-0.12.7]";

    private boolean enabled;

    @Override
    public void onLoad(String mixinPackage) {
        ModFileInfo file = LoadingModList.get().getModFileById(MODID);
        if (file == null || file.getMods().isEmpty()) {
            LOGGER.info("Sculk Horde isn't installed; its lag-fix mixins are off");
            return;
        }
        ArtifactVersion version = file.getMods().get(0).getVersion();
        try {
            enabled = VersionRange.createFromVersionSpec(CHECKED_RANGE).containsVersion(version);
        } catch (InvalidVersionSpecificationException e) {
            enabled = false;
        }
        if (enabled) {
            LOGGER.info("Sculk Horde {} found; applying its lag-fix mixins", version);
        } else {
            LOGGER.warn("Sculk Horde {} isn't the checked version {}; its lag-fix mixins are off until they are rechecked",
                version, CHECKED_RANGE);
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
    }
}
