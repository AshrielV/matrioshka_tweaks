package matrioshka.tweaks.pipegas;

import matrioshka.tweaks.TweaksConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;

/**
 * An open Supplementaries faucet on a tank of liquid gas. Supplementaries pours from a tank in
 * 250 mB "bottles", up to 4 (1000 mB) a pour, then waits 20 ticks per bottle before the next
 * pour; a liquid gas has nowhere to go, so the faucet did nothing. This takes the same pour: as
 * many whole bottles as the tank holds, up to 4, and puts the same amount of gas
 * (faucetGas.gasUnitsPerBucket units per 1000 mB, 16 per bottle) as a full-density ball of gas
 * blocks into the block below the faucet and around it (see GasPlacer). Only the liquid for the
 * gas actually placed is drained, and the wait is 20 ticks per bottle of it, as Supplementaries
 * does. With no open air below, or in a dimension the gas's Adpother config leaves out, nothing
 * pours. A tank or other fluid container right below is left to Supplementaries, which fills it
 * with the liquid.
 */
public final class FaucetGas {
    private static final int BOTTLE_MB = 250;
    private static final int MAX_BOTTLES = 4;
    private static final int TICKS_PER_BOTTLE = 20;

    private FaucetGas() {}

    /**
     * Answers the faucet's pour. Returns -1 to leave it to Supplementaries, else the wait in ticks
     * before the next pour (0 when nothing poured).
     */
    public static int pour(Level level, BlockPos faucet, BlockState state) {
        if (!(level instanceof ServerLevel server) || !TweaksConfig.FAUCET_GAS_ENABLED.get()
            || !state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return -1;
        }
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        BlockEntity back = level.getBlockEntity(faucet.relative(facing.getOpposite()));
        if (back == null) {
            return -1;
        }
        IFluidHandler tank = back.getCapability(ForgeCapabilities.FLUID_HANDLER, facing).resolve().orElse(null);
        if (tank == null) {
            return -1;
        }
        BlockPos below = faucet.below();
        BlockEntity under = level.getBlockEntity(below);
        if (under != null && under.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.UP).isPresent()) {
            return -1;
        }
        FluidStack offered = tank.drain(BOTTLE_MB * MAX_BOTTLES, IFluidHandler.FluidAction.SIMULATE);
        Block gas = offered.isEmpty() ? null : PipeGas.gasFor(offered.getFluid());
        if (gas == null || !GasRelease.isGasBlock(gas)) {
            return -1;
        }
        int bottles = offered.getAmount() / BOTTLE_MB;
        if (bottles <= 0 || !GasRelease.allowedIn(server, gas)) {
            return 0;
        }
        int perBucket = TweaksConfig.FAUCET_GAS_UNITS_PER_BUCKET.get();
        int mb = bottles * BOTTLE_MB;
        int placed = GasPlacer.place(server, below, gas, (int) ((long) mb * perBucket / 1000));
        if (placed <= 0) {
            return 0;
        }
        // Rounded up, so the faucet never makes gas from nothing.
        int drain = (int) Math.min(mb, (placed * 1000L + perBucket - 1) / perBucket);
        FluidStack take = offered.copy();
        take.setAmount(drain);
        tank.drain(take, IFluidHandler.FluidAction.EXECUTE);
        back.setChanged();
        return ((drain + BOTTLE_MB - 1) / BOTTLE_MB) * TICKS_PER_BOTTLE;
    }
}
