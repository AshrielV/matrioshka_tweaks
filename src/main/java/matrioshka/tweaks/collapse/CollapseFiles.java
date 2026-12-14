package matrioshka.tweaks.collapse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import matrioshka.tweaks.MatrioshkaTweaks;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * File work the Reset Charge doesn't do for us. Every delete is limited to one folder named
 * after one dimension, inside the expected parent; never a whole datapacks or dimensions folder.
 */
final class CollapseFiles {
    /** Folder names a dimension path may produce: one segment, no dots or separators. */
    private static final Pattern SAFE_NAME = Pattern.compile("[a-z0-9_\\-]+");

    private CollapseFiles() {}

    /** Fallback when the Reset Charge can't run: delete world/datapacks/<path>/. */
    static void deleteDatapack(MinecraftServer server, ResourceLocation dimension) {
        Path parent = server.getWorldPath(LevelResource.DATAPACK_DIR);
        deleteChild(parent, dimension.getPath());
    }

    static boolean datapackExists(Path worldRoot, ResourceLocation dimension) {
        if (!SAFE_NAME.matcher(dimension.getPath()).matches()) {
            return true;
        }
        return Files.exists(worldRoot.resolve("datapacks").resolve(dimension.getPath()));
    }

    /**
     * Before worlds load: delete world/dimensions/<ns>/<path>/ for each collapsed world whose
     * datapack is gone. Reads our saved data straight from disk, since no level exists yet.
     */
    static void deleteCollapsedRegions(MinecraftServer server) {
        Path root = server.getWorldPath(LevelResource.ROOT);
        Path file = root.resolve("data").resolve(CollapseData.NAME + ".dat");
        if (!Files.isRegularFile(file)) {
            return;
        }
        CompoundTag tag;
        try {
            tag = NbtIo.readCompressed(file.toFile());
        } catch (IOException e) {
            MatrioshkaTweaks.LOGGER.error("Couldn't read {}; no region folders deleted", file, e);
            return;
        }
        for (CollapseData.Record r : CollapseData.readRecords(tag.getCompound("data"))) {
            if (!r.collapsed || datapackExists(root, r.dimension)) {
                continue;
            }
            if (!SAFE_NAME.matcher(r.dimension.getNamespace()).matches()) {
                continue;
            }
            Path parent = root.resolve("dimensions").resolve(r.dimension.getNamespace());
            deleteChild(parent, r.dimension.getPath());
        }
    }

    private static void deleteChild(Path parent, String name) {
        if (!SAFE_NAME.matcher(name).matches()) {
            MatrioshkaTweaks.LOGGER.error("Refusing to delete '{}' under {}: not a plain folder name", name, parent);
            return;
        }
        Path target = parent.resolve(name).normalize();
        if (!parent.normalize().equals(target.getParent()) || !Files.isDirectory(target)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(target)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.delete(p);
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            });
            MatrioshkaTweaks.LOGGER.info("Deleted {}", target);
        } catch (IOException | RuntimeException e) {
            MatrioshkaTweaks.LOGGER.error("Couldn't fully delete {}", target, e);
        }
    }
}
