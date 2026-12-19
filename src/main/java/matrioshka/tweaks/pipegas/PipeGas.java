package matrioshka.tweaks.pipegas;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import matrioshka.tweaks.MatrioshkaTweaks;
import matrioshka.tweaks.TweaksConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Liquid gas leaving an open Create pipe end becomes gas. MATRIOSHKA's liquid gases are KubeJS
 * fluids with no block, so Create would accept them at the pipe's full flow and delete them. For
 * a fluid listed in pipeGas.fluids the open end instead takes only what it may release (at most
 * pipeGas.maxGasBlocksPerSecond gas blocks' worth a second, so a fast pump backs up like a pipe
 * into a nearly full tank) and turns every pipeGas.mbPerGasBlock mB into one block of the listed
 * gas (one Adpother gas unit, the light gas block a vacuum bag collects as one gas item), released
 * where Adpother itself would release it. Leftover mB under one block stay with that open end for
 * the next tick; they are not saved, so a pipe unloaded mid-block loses under 16 mB.
 */
public final class PipeGas {
    private PipeGas() {}

    /** Per open end: release allowance in mB, the tick it was last topped up, and mB not yet a block. */
    public static final class Valve {
        double allowance;
        long lastTick = Long.MIN_VALUE;
        int owed;
    }

    private static List<? extends String> cachedSource;
    private static Map<Fluid, Block> cachedMap = Map.of();

    /**
     * Answers the open end's fill(). Returns -1 to leave the fluid to Create (not a listed fluid,
     * feature off, client side, or the gas block missing), else the mB taken.
     */
    public static int fill(Level level, BlockPos pipePos, BlockPos outputPos, FluidStack resource,
                           boolean simulate, Valve valve) {
        if (resource.isEmpty() || !(level instanceof ServerLevel server) || !TweaksConfig.PIPE_GAS_ENABLED.get()) {
            return -1;
        }
        Block gas = gasFor(resource.getFluid());
        if (gas == null) {
            return -1;
        }
        // The checks Create makes before spilling (loaded, room in front of the open end), and gas
        // already in front doesn't block it.
        if (!server.isLoaded(outputPos)) {
            return 0;
        }
        BlockState front = server.getBlockState(outputPos);
        if (!front.canBeReplaced() && !front.hasProperty(BlockStateProperties.WATERLOGGED)
            && !GasRelease.isGasBlock(front.getBlock()) && !front.is(gas)) {
            return 0;
        }

        int perBlock = TweaksConfig.PIPE_GAS_MB_PER_BLOCK.get();
        double perTick = TweaksConfig.PIPE_GAS_MAX_BLOCKS_PER_SECOND.get() * perBlock / 20.0;
        // Up to one second's worth can build up, and always at least one block's worth.
        double most = Math.max(perBlock, perTick * 20.0);
        long now = server.getGameTime();
        if (now != valve.lastTick) {
            long ticks = valve.lastTick == Long.MIN_VALUE ? 1 : Math.max(0, now - valve.lastTick);
            valve.allowance = Math.min(most, valve.allowance + Math.min(ticks, 20) * perTick);
            valve.lastTick = now;
        }
        int taken = (int) Math.min(resource.getAmount(), Math.floor(valve.allowance));
        if (taken <= 0 || simulate) {
            return Math.max(taken, 0);
        }
        valve.allowance -= taken;
        valve.owed += taken;
        int blocks = valve.owed / perBlock;
        if (blocks > 0) {
            valve.owed -= blocks * perBlock;
            Direction out = Direction.fromDelta(
                outputPos.getX() - pipePos.getX(), outputPos.getY() - pipePos.getY(), outputPos.getZ() - pipePos.getZ());
            GasRelease.release(server, outputPos, out == null ? Direction.UP : out, gas, blocks);
        }
        return taken;
    }

    /** The gas block for a fluid, or null if it isn't listed or the gas block doesn't exist. */
    static Block gasFor(Fluid fluid) {
        List<? extends String> source = TweaksConfig.PIPE_GAS_FLUIDS.get();
        if (source != cachedSource) {
            cachedMap = parse(source);
            cachedSource = source;
        }
        return cachedMap.get(fluid);
    }

    private static Map<Fluid, Block> parse(List<? extends String> entries) {
        Map<Fluid, Block> map = new HashMap<>();
        for (String entry : entries) {
            String[] parts = entry.split("=", 2);
            ResourceLocation fluidId = parts.length == 2 ? ResourceLocation.tryParse(parts[0].trim()) : null;
            ResourceLocation gasId = parts.length == 2 ? ResourceLocation.tryParse(parts[1].trim()) : null;
            if (fluidId == null || gasId == null) {
                MatrioshkaTweaks.LOGGER.warn("pipeGas.fluids: can't read '{}' (want fluid=gas)", entry);
                continue;
            }
            Fluid fluid = ForgeRegistries.FLUIDS.getValue(fluidId);
            Block gas = ForgeRegistries.BLOCKS.getValue(gasId);
            if (fluid == null || !ForgeRegistries.FLUIDS.containsKey(fluidId)) {
                MatrioshkaTweaks.LOGGER.warn("pipeGas.fluids: no fluid {}; skipped", fluidId);
                continue;
            }
            if (gas == null || !ForgeRegistries.BLOCKS.containsKey(gasId)) {
                MatrioshkaTweaks.LOGGER.warn("pipeGas.fluids: no gas block {}; {} spills as Create normally does", gasId, fluidId);
                continue;
            }
            map.put(fluid, gas);
        }
        return map;
    }
}
