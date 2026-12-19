package matrioshka.tweaks.spill;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import matrioshka.tweaks.MatrioshkaTweaks;
import matrioshka.tweaks.TweaksConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;

/**
 * Ultimate Stone's spill: while a player or a Create Mechanical Drill mines a spill block (it
 * stays unbreakable), items from Randomium's loot pool are flung out of the face being mined.
 * Randomium picks the items itself (Randomium.getRandomItem), so its blacklist tag, whitelist
 * mode and mod blacklist apply exactly as they do to Randomium ore.
 *
 * The rate is items per second = mining speed x spill.itemsPerSecondPerSpeed, capped at
 * spill.maxItemsPerSecond. Each miner keeps the fraction of an item it is owed between ticks.
 */
public final class Spill {
    private static final String RANDOMIUM = "randomium";

    private static Boolean randomiumLoaded;
    private static boolean randomiumBroken;
    private static List<? extends String> cachedBlockIds;
    private static Set<Block> cachedBlocks = Set.of();
    private static String cachedReferenceId;
    private static BlockState cachedReference = Blocks.DEEPSLATE.defaultBlockState();

    private Spill() {}

    /** True if spilling is on and Randomium is there to pick the items. */
    public static boolean active() {
        if (randomiumLoaded == null) {
            randomiumLoaded = ModList.get().isLoaded(RANDOMIUM);
            if (!randomiumLoaded) {
                MatrioshkaTweaks.LOGGER.info("Randomium isn't installed; Ultimate Stone doesn't spill items");
            }
        }
        if (!randomiumLoaded || randomiumBroken) {
            return false;
        }
        try {
            return TweaksConfig.SPILL_ENABLED.get();
        } catch (IllegalStateException notLoaded) {
            return false;
        }
    }

    public static boolean isSpillBlock(BlockState state) {
        List<? extends String> ids = TweaksConfig.SPILL_BLOCKS.get();
        if (ids != cachedBlockIds) {
            Set<Block> blocks = new HashSet<>();
            for (String id : ids) {
                ResourceLocation rl = ResourceLocation.tryParse(id);
                if (rl != null && BuiltInRegistries.BLOCK.containsKey(rl)) {
                    blocks.add(BuiltInRegistries.BLOCK.get(rl));
                }
            }
            cachedBlocks = blocks;
            cachedBlockIds = ids;
        }
        return cachedBlocks.contains(state.getBlock());
    }

    /** The block a player's mining speed is measured against. */
    public static BlockState speedReference() {
        String id = TweaksConfig.SPILL_SPEED_REFERENCE.get();
        if (!id.equals(cachedReferenceId)) {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            cachedReference = rl != null && BuiltInRegistries.BLOCK.containsKey(rl)
                ? BuiltInRegistries.BLOCK.get(rl).defaultBlockState()
                : Blocks.DEEPSLATE.defaultBlockState();
            cachedReferenceId = id;
        }
        return cachedReference;
    }

    /**
     * Adds one tick's worth of items for this mining speed to the owed fraction and returns how
     * many whole items to spill now; the caller keeps {@code owed[0]} between ticks.
     */
    public static int itemsThisTick(double speed, double[] owed) {
        double perSecond = Math.min(Math.max(speed, 0) * TweaksConfig.SPILL_ITEMS_PER_SPEED.get(),
            TweaksConfig.SPILL_MAX_PER_SECOND.get());
        owed[0] += perSecond / 20.0;
        int whole = (int) owed[0];
        owed[0] -= whole;
        return whole;
    }

    /**
     * Flings {@code count} random items out of a point, along {@code out} (a unit vector), with a
     * little spread and lift. Items start within {@code spreadRadius} of {@code origin}, across
     * the plane facing {@code out}.
     */
    public static void fling(ServerLevel level, Vec3 origin, Vec3 out, int count, double spreadRadius) {
        if (count <= 0 || !level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)) {
            return;
        }
        RandomSource random = level.random;
        double launch = TweaksConfig.SPILL_LAUNCH_SPEED.get();
        int lifespan = TweaksConfig.SPILL_ITEM_LIFESPAN_SECONDS.get() * 20;
        // Two axes across the face, for the spread.
        Vec3 a = Math.abs(out.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 u = out.cross(a).normalize();
        Vec3 v = out.cross(u).normalize();
        for (int i = 0; i < count; i++) {
            ItemStack stack = randomItem(level, random);
            if (stack.isEmpty()) {
                continue;
            }
            double du = (random.nextDouble() * 2 - 1) * spreadRadius;
            double dv = (random.nextDouble() * 2 - 1) * spreadRadius;
            Vec3 pos = origin.add(u.scale(du)).add(v.scale(dv));
            double speed = launch * (0.7 + random.nextDouble() * 0.6);
            Vec3 motion = out.scale(speed)
                .add(u.scale((random.nextDouble() * 2 - 1) * launch * 0.4))
                .add(v.scale((random.nextDouble() * 2 - 1) * launch * 0.4))
                .add(0, launch * 0.3, 0);
            ItemEntity item = new ItemEntity(level, pos.x, pos.y, pos.z, stack, motion.x, motion.y, motion.z);
            item.setDefaultPickUpDelay();
            if (lifespan > 0) {
                item.lifespan = lifespan;
            }
            level.addFreshEntity(item);
        }
        if (random.nextInt(3) == 0) {
            level.playSound(null, origin.x, origin.y, origin.z, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS,
                0.25f, 0.8f + random.nextFloat() * 0.6f);
        }
    }

    /** Flings items straight out of one face of the block at {@code pos}. */
    public static void flingFromFace(ServerLevel level, BlockPos pos, Direction face, int count) {
        Vec3 out = Vec3.atLowerCornerOf(face.getNormal());
        Vec3 origin = Vec3.atCenterOf(pos).add(out.scale(0.6));
        fling(level, origin, out, count, 0.3);
    }

    private static ItemStack randomItem(ServerLevel level, RandomSource random) {
        try {
            return RandomiumBridge.randomItem(level, random);
        } catch (LinkageError | RuntimeException e) {
            randomiumBroken = true;
            MatrioshkaTweaks.LOGGER.error("Randomium's item picker failed; Ultimate Stone stops spilling until restart", e);
            return ItemStack.EMPTY;
        }
    }
}
