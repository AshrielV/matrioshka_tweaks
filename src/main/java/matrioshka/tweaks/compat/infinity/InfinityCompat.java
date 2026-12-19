package matrioshka.tweaks.compat.infinity;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Optional;
import matrioshka.tweaks.MatrioshkaTweaks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Calls into Infinite Dimensions by reflection, so the build needs no Infinite Dimensions jar.
 * Checked against the live 2.7.3+1.20.1 jar (SHA-256 53f5c566...):
 * <ul>
 *   <li>{@code TimeBombBlock.eraseWorld(ServerLevel)}, package-private: marks the level
 *       timebombed, then deletes {@code datapacks/<path>}. This is the Reset Charge.</li>
 *   <li>{@code InfinityMethods.isTimebombed(ServerLevel)}, public static.</li>
 *   <li>{@code InfinityPortalBlockEntity.getDimension()}, public, returns the target id.</li>
 *   <li>{@code Timebombable.infinity$getTimebombProgress()}, mixed into ServerLevel: ticks since the
 *       erase. Players take {@code infinity:world_ceased} damage every 4 ticks once it passes 200,
 *       1 point up to 400 and 2 points after.</li>
 *   <li>{@code InfinityMod.provider} (public static) and its {@code getPortalKeyAsItem()}, public,
 *       an {@code Optional<Item>}: the portal key from Infinite Dimensions' config.</li>
 * </ul>
 * If any of these is missing, the collapse falls back to deleting the datapack folder itself.
 */
public final class InfinityCompat {
    public static final String MODID = "infinity";
    public static final ResourceLocation TIMEBOMB_BLOCK = new ResourceLocation(MODID, "timebomb");
    public static final ResourceLocation PORTAL_BLOCK_ENTITY = new ResourceLocation(MODID, "neither_portal");

    private static final String PKG = "net.codexarchonic.infinity.";

    private static boolean initialised;
    private static Method eraseWorld;
    private static Method isTimebombed;
    private static Method getPortalDimension;
    private static Class<?> portalClass;
    private static Method getTimebombProgress;
    private static Field provider;
    private static Method getPortalKey;

    private InfinityCompat() {}

    public static boolean isLoaded() {
        return ModList.get().isLoaded(MODID);
    }

    private static synchronized void init() {
        if (initialised) {
            return;
        }
        initialised = true;
        if (!isLoaded()) {
            return;
        }
        try {
            Class<?> timeBomb = Class.forName(PKG + "block.custom.TimeBombBlock");
            eraseWorld = timeBomb.getDeclaredMethod("eraseWorld", ServerLevel.class);
            eraseWorld.setAccessible(true);
        } catch (ReflectiveOperationException | RuntimeException e) {
            MatrioshkaTweaks.LOGGER.error("Can't find TimeBombBlock.eraseWorld; collapses will delete the datapack folder directly", e);
            eraseWorld = null;
        }
        try {
            isTimebombed = Class.forName(PKG + "util.InfinityMethods").getMethod("isTimebombed", ServerLevel.class);
        } catch (ReflectiveOperationException | RuntimeException e) {
            MatrioshkaTweaks.LOGGER.error("Can't find InfinityMethods.isTimebombed", e);
            isTimebombed = null;
        }
        try {
            portalClass = Class.forName(PKG + "block.entity.InfinityPortalBlockEntity");
            getPortalDimension = portalClass.getMethod("getDimension");
        } catch (ReflectiveOperationException | RuntimeException e) {
            MatrioshkaTweaks.LOGGER.error("Can't find InfinityPortalBlockEntity.getDimension; anchors can't bind", e);
            portalClass = null;
            getPortalDimension = null;
        }
        try {
            getTimebombProgress = Class.forName(PKG + "access.Timebombable").getMethod("infinity$getTimebombProgress");
        } catch (ReflectiveOperationException | RuntimeException e) {
            MatrioshkaTweaks.LOGGER.error("Can't find Timebombable.infinity$getTimebombProgress; the collapse damage won't ramp", e);
            getTimebombProgress = null;
        }
        try {
            provider = Class.forName(PKG + "InfinityMod").getField("provider");
            getPortalKey = provider.getType().getMethod("getPortalKeyAsItem");
        } catch (ReflectiveOperationException | RuntimeException e) {
            MatrioshkaTweaks.LOGGER.error("Can't find Infinite Dimensions' portal key setting; a key thrown at a collapsed world isn't turned away", e);
            provider = null;
            getPortalKey = null;
        }
    }

    /** The portal key item from Infinite Dimensions' config, or null if there is none or it can't be read. */
    public static Item portalKey() {
        init();
        if (getPortalKey == null) {
            return null;
        }
        try {
            Object p = provider.get(null);
            if (p == null) {
                return null;
            }
            Object key = getPortalKey.invoke(p);
            return key instanceof Optional<?> o && o.orElse(null) instanceof Item item ? item : null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** Ticks since this level was erased, or -1 if that can't be read. */
    public static int timebombProgress(ServerLevel level) {
        init();
        if (getTimebombProgress == null || !getTimebombProgress.getDeclaringClass().isInstance(level)) {
            return -1;
        }
        try {
            return (Integer) getTimebombProgress.invoke(level);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return -1;
        }
    }

    /** Runs the Reset Charge's own erase on this level. Returns false if that wasn't possible. */
    public static boolean eraseWorld(ServerLevel level) {
        init();
        if (eraseWorld == null) {
            return false;
        }
        Block block = ForgeRegistries.BLOCKS.getValue(TIMEBOMB_BLOCK);
        if (block == null || !eraseWorld.getDeclaringClass().isInstance(block)) {
            MatrioshkaTweaks.LOGGER.error("Block {} is missing or isn't a TimeBombBlock", TIMEBOMB_BLOCK);
            return false;
        }
        try {
            eraseWorld.invoke(block, level);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            MatrioshkaTweaks.LOGGER.error("Reset Charge erase failed for {}", level.dimension().location(), e);
            return false;
        }
    }

    public static boolean isTimebombed(ServerLevel level) {
        init();
        if (isTimebombed == null) {
            return false;
        }
        try {
            return (Boolean) isTimebombed.invoke(null, level);
        } catch (ReflectiveOperationException | RuntimeException e) {
            MatrioshkaTweaks.LOGGER.error("isTimebombed failed for {}", level.dimension().location(), e);
            return false;
        }
    }

    /** The dimension an Infinite Dimensions portal leads to, or null if this isn't one. */
    public static ResourceLocation portalDimension(BlockEntity be) {
        init();
        if (portalClass == null || !portalClass.isInstance(be)) {
            return null;
        }
        try {
            Object id = getPortalDimension.invoke(be);
            return id instanceof ResourceLocation rl ? rl : null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            MatrioshkaTweaks.LOGGER.error("Reading a portal's dimension failed at {}", be.getBlockPos(), e);
            return null;
        }
    }
}
