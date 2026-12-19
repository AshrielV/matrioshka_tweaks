package matrioshka.tweaks.pipegas;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import matrioshka.tweaks.MatrioshkaTweaks;
import matrioshka.tweaks.TweaksConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * A filled gas jar thrown like a Supplementaries brick (the pack puts the jars in
 * supplementaries:throwable_bricks), or fired from a dispenser, bursts where it breaks. The thrown
 * brick (entity supplementaries:brick_projectile) fires Forge's ProjectileImpactEvent just before
 * it breaks; if nothing cancels that, the jar's gasJars.unitsPerJar gas units (64)
 * become a ball of its Adpother gas at the highest density (see GasPlacer), centred on the open
 * block in front of the face it hit, or the block it hit an entity in. Whatever doesn't fit in the
 * open air there drops as that gas's items at the break spot, so no gas is lost. In a dimension the
 * gas's Adpother config leaves out, it all drops as items. The jar itself is used up, as a thrown
 * brick is.
 */
public final class GasJars {
    private GasJars() {}

    private static List<? extends String> cachedSource;
    private static Map<Item, Block> cachedMap = Map.of();

    private static final ResourceLocation BRICK = new ResourceLocation("supplementaries", "brick_projectile");

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onImpact(ProjectileImpactEvent event) {
        Entity projectile = event.getProjectile();
        if (!event.isCanceled() && BRICK.equals(ForgeRegistries.ENTITY_TYPES.getKey(projectile.getType()))) {
            onBrickHit(projectile, event.getRayTraceResult());
        }
    }

    private static void onBrickHit(Entity projectile, HitResult hit) {
        if (!(projectile.level() instanceof ServerLevel level) || hit == null || hit.getType() == HitResult.Type.MISS
            || !(projectile instanceof ItemSupplier supplier) || !TweaksConfig.GAS_JARS_ENABLED.get()) {
            return;
        }
        ItemStack jar = supplier.getItem();
        Block gas = jar.isEmpty() ? null : gasFor(jar.getItem());
        if (gas == null || !GasRelease.isGasBlock(gas)) {
            return;
        }
        BlockPos center = hit instanceof BlockHitResult blockHit
            ? blockHit.getBlockPos().relative(blockHit.getDirection())
            : BlockPos.containing(hit.getLocation());
        int units = TweaksConfig.GAS_JARS_UNITS.get();
        int placed = GasRelease.allowedIn(level, gas) ? GasPlacer.place(level, center, gas, units) : 0;
        dropItems(level, hit.getLocation(), gas, units - placed);
    }

    private static void dropItems(ServerLevel level, Vec3 at, Block gas, int count) {
        if (count <= 0) {
            return;
        }
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(gas);
        Item item = id == null ? Items.AIR : ForgeRegistries.ITEMS.getValue(id);
        if (item == null || item == Items.AIR) {
            item = gas.asItem();
        }
        if (item == Items.AIR) {
            MatrioshkaTweaks.LOGGER.warn("gasJars: {} has no item; {} gas units that didn't fit were lost", id, count);
            return;
        }
        int perStack = Math.max(1, new ItemStack(item).getMaxStackSize());
        while (count > 0) {
            int n = Math.min(perStack, count);
            ItemEntity drop = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(item, n));
            drop.setDefaultPickUpDelay();
            level.addFreshEntity(drop);
            count -= n;
        }
    }

    static Block gasFor(Item jar) {
        List<? extends String> source = TweaksConfig.GAS_JARS.get();
        if (source != cachedSource) {
            cachedMap = parse(source);
            cachedSource = source;
        }
        return cachedMap.get(jar);
    }

    private static Map<Item, Block> parse(List<? extends String> entries) {
        Map<Item, Block> map = new HashMap<>();
        for (String entry : entries) {
            String[] parts = entry.split("=", 2);
            ResourceLocation itemId = parts.length == 2 ? ResourceLocation.tryParse(parts[0].trim()) : null;
            ResourceLocation gasId = parts.length == 2 ? ResourceLocation.tryParse(parts[1].trim()) : null;
            if (itemId == null || gasId == null) {
                MatrioshkaTweaks.LOGGER.warn("gasJars.jars: can't read '{}' (want jar=gas)", entry);
                continue;
            }
            if (!ForgeRegistries.ITEMS.containsKey(itemId)) {
                MatrioshkaTweaks.LOGGER.warn("gasJars.jars: no item {}; skipped", itemId);
                continue;
            }
            if (!ForgeRegistries.BLOCKS.containsKey(gasId)) {
                MatrioshkaTweaks.LOGGER.warn("gasJars.jars: no gas block {}; {} breaks like a brick", gasId, itemId);
                continue;
            }
            map.put(ForgeRegistries.ITEMS.getValue(itemId), ForgeRegistries.BLOCKS.getValue(gasId));
        }
        return map;
    }
}
