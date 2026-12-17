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
 * Applies the Scorched Guns raid-save fix only to the build it was checked against.
 * An update only turns the fix off, with a warning in the log, instead of stopping the server.
 */
public class ScorchedGunsMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOGGER = LoggerFactory.getLogger("matrioshka_tweaks");
    private static final String MODID = "scguns";
    private static final String CHECKED_RANGE = "[0.5.5,0.5.6)";

    private boolean enabled;

    @Override
    public void onLoad(String mixinPackage) {
        ModFileInfo file = LoadingModList.get().getModFileById(MODID);
        if (file == null || file.getMods().isEmpty()) {
            LOGGER.info("Scorched Guns isn't installed; its raid-save fix is off");
            return;
        }
        ArtifactVersion version = file.getMods().get(0).getVersion();
        try {
            enabled = VersionRange.createFromVersionSpec(CHECKED_RANGE).containsVersion(version);
        } catch (InvalidVersionSpecificationException e) {
            enabled = false;
        }
        if (enabled) {
            LOGGER.info("Scorched Guns {} found; applying its raid-save fix", version);
        } else {
            LOGGER.warn("Scorched Guns {} isn't the checked version {}; its raid-save fix is off until it is rechecked",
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
