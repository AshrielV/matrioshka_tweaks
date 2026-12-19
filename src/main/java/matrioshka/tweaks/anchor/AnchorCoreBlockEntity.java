package matrioshka.tweaks.anchor;

import java.text.NumberFormat;
import java.util.Locale;
import matrioshka.tweaks.ModRegistry;
import matrioshka.tweaks.TweaksConfig;
import matrioshka.tweaks.collapse.CollapseData;
import matrioshka.tweaks.collapse.CollapseEvents;
import matrioshka.tweaks.compat.infinity.InfinityCompat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Holds one Infinite Dimensions world open. Bound on placement to the portal it sits next to,
 * it takes FE from any face into a buffer of 20 ticks' worth of {@code fePerTick}. Every second,
 * on the overworld's game-time boundary, the buffer is checked and emptied: full means that second
 * is paid, so only a steady feed at the full rate holds the world. A paid second is recorded in the
 * overworld's collapse data, so the timer sees it even while this block's chunk is unloaded.
 */
public class AnchorCoreBlockEntity extends BlockEntity {
    private ResourceLocation boundDimension;
    private int energy;
    private boolean ticketsHeld;
    private int ticketRadius;
    private boolean claimed;
    /** FE taken in since the last window closed. */
    private long receivedInWindow;
    /** Average FE/t taken in over the last full second; shown by Jade. */
    private int inputPerTick;
    /** Comparator output, 0 to 15, from the bound world's time left; updated every second. */
    private int comparatorSignal;

    private final IEnergyStorage storage = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            if (!canReceive() || maxReceive <= 0) {
                return 0;
            }
            int accepted = Math.min(maxReceive, Math.max(0, capacity() - energy));
            if (!simulate && accepted > 0) {
                energy += accepted;
                receivedInWindow += accepted;
                setChanged();
            }
            return accepted;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return energy;
        }

        @Override
        public int getMaxEnergyStored() {
            return capacity();
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return boundDimension != null && claimed;
        }
    };
    private LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> storage);

    public AnchorCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.ANCHOR_CORE_BE.get(), pos, state);
    }

    /** One window's worth of the rate: 20 ticks of fePerTick. */
    private static int capacity() {
        return TweaksConfig.ANCHOR_COST_PER_TICK.get() * TweaksConfig.ANCHOR_WINDOW_TICKS;
    }

    public ResourceLocation boundDimension() {
        return boundDimension;
    }

    /** Average FE per tick fed in over the last second. */
    public int inputPerTick() {
        return inputPerTick;
    }

    public int storedEnergy() {
        return energy;
    }

    public int comparatorSignal() {
        return comparatorSignal;
    }

    /**
     * 0 with no time left (or no world held by this anchor), 15 at the full collapseDelayTicks,
     * and 1 to 14 in between, the way a container counts: any time left gives at least 1.
     */
    static int signalFor(long left, long max) {
        if (left <= 0 || max <= 0) {
            return 0;
        }
        if (left >= max) {
            return 15;
        }
        return 1 + (int) (14 * left / max);
    }

    // ---- ticking ----

    public static void serverTick(Level level, BlockPos pos, BlockState state, AnchorCoreBlockEntity be) {
        if (level instanceof ServerLevel serverLevel) {
            be.tickServer(serverLevel, state);
        }
    }

    private void tickServer(ServerLevel level, BlockState state) {
        MinecraftServer server = level.getServer();
        CollapseData data = null;
        if (boundDimension != null && InfinityCompat.isLoaded()) {
            data = CollapseData.get(server);
            CollapseData.Record record = data.getOrCreate(boundDimension);
            claimed = !record.collapsed && claim(server, data, record);
            if (claimed) {
                holdTickets(level);
            } else {
                releaseTickets(level);
            }
        }
        long now = CollapseData.now(server);
        if (now % TweaksConfig.ANCHOR_WINDOW_TICKS != 0) {
            return;
        }
        // Close this second's window: a full buffer pays for it, and the buffer always empties.
        inputPerTick = (int) Math.min(Integer.MAX_VALUE, receivedInWindow / TweaksConfig.ANCHOR_WINDOW_TICKS);
        receivedInWindow = 0;
        boolean paid = claimed && data != null && energy >= capacity();
        if (paid) {
            data.recordPayment(boundDimension, now);
        }
        if (energy != 0) {
            energy = 0;
            setChanged();
        }
        int signal = 0;
        if (claimed && data != null) {
            CollapseData.Record record = data.get(boundDimension);
            if (record != null && !record.collapsed) {
                long max = TweaksConfig.COLLAPSE_DELAY_TICKS.get();
                // A world nobody has entered yet still has its full time.
                signal = signalFor(record.started() ? CollapseEvents.ticksLeft(data, record, now) : max, max);
            }
        }
        if (state.getValue(AnchorCoreBlock.POWERED) != paid) {
            level.setBlock(worldPosition, state.setValue(AnchorCoreBlock.POWERED, paid), Block.UPDATE_CLIENTS);
        }
        if (signal != comparatorSignal) {
            comparatorSignal = signal;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    /** Takes or keeps the world's single anchor slot. */
    private boolean claim(MinecraftServer server, CollapseData data, CollapseData.Record record) {
        GlobalPos me = GlobalPos.of(level.dimension(), worldPosition);
        if (me.equals(record.anchor)) {
            return true;
        }
        if (record.anchor == null || claimIsStale(server, record.anchor)) {
            data.setAnchor(record, me);
            return true;
        }
        return false;
    }

    private static boolean claimIsStale(MinecraftServer server, GlobalPos claim) {
        ServerLevel other = server.getLevel(claim.dimension());
        if (other == null) {
            return true;
        }
        // Only look at loaded chunks; a live core keeps its own chunk loaded.
        return other.isLoaded(claim.pos()) && !other.getBlockState(claim.pos()).is(ModRegistry.ANCHOR_CORE.get());
    }

    private void holdTickets(ServerLevel level) {
        int radius = TweaksConfig.CHUNK_RADIUS.get();
        if (ticketsHeld && radius == ticketRadius) {
            return;
        }
        if (ticketsHeld) {
            AnchorChunks.set(level, worldPosition, ticketRadius, false);
        }
        AnchorChunks.set(level, worldPosition, radius, true);
        ticketsHeld = true;
        ticketRadius = radius;
    }

    private void releaseTickets(ServerLevel level) {
        if (ticketsHeld) {
            AnchorChunks.set(level, worldPosition, ticketRadius, false);
            ticketsHeld = false;
        }
    }

    // ---- binding and player feedback ----

    /** Binds to the nearest Infinite Dimensions portal within bindRadius. */
    public void tryBind(ServerPlayer player) {
        if (!(level instanceof ServerLevel serverLevel) || boundDimension != null) {
            return;
        }
        int r = TweaksConfig.BIND_RADIUS.get();
        ResourceLocation found = null;
        ResourceLocation rejected = null;
        double best = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-r, -r, -r), worldPosition.offset(r, r, r))) {
            if (!serverLevel.isLoaded(p)) {
                continue;
            }
            BlockEntity be = serverLevel.getBlockEntity(p);
            if (be == null || !InfinityCompat.PORTAL_BLOCK_ENTITY.equals(ForgeRegistries.BLOCK_ENTITY_TYPES.getKey(be.getType()))) {
                continue;
            }
            ResourceLocation target = InfinityCompat.portalDimension(be);
            if (target == null) {
                continue;
            }
            if (!TweaksConfig.isCollapsible(target)) {
                rejected = target;
                continue;
            }
            double d = p.distSqr(worldPosition);
            if (d < best) {
                best = d;
                found = target;
            }
        }
        if (found == null) {
            if (player != null) {
                tell(player, rejected != null
                    ? Component.translatable("message.matrioshka_tweaks.not_collapsible", rejected.toString())
                    : Component.translatable("message.matrioshka_tweaks.no_portal", r), ChatFormatting.YELLOW);
            }
            return;
        }
        boundDimension = found;
        setChanged();
        if (player != null) {
            tell(player, Component.translatable("message.matrioshka_tweaks.bound", found.toString()), ChatFormatting.LIGHT_PURPLE);
            CollapseData data = CollapseData.get(serverLevel.getServer());
            CollapseData.Record record = data.get(found);
            if (record != null && record.collapsed) {
                tell(player, Component.translatable("message.matrioshka_tweaks.already_collapsed", found.toString()), ChatFormatting.RED);
            } else if (record != null && record.anchor != null
                && !record.anchor.equals(GlobalPos.of(serverLevel.dimension(), worldPosition))
                && !claimIsStale(serverLevel.getServer(), record.anchor)) {
                tell(player, otherAnchor(record), ChatFormatting.YELLOW);
            }
        }
    }

    public void onUse(ServerPlayer player) {
        if (boundDimension == null) {
            tryBind(player);
            if (boundDimension == null) {
                tell(player, Component.translatable("message.matrioshka_tweaks.unbound", TweaksConfig.BIND_RADIUS.get()), ChatFormatting.YELLOW);
            }
            return;
        }
        MinecraftServer server = player.server;
        CollapseData data = CollapseData.get(server);
        CollapseData.Record record = data.get(boundDimension);
        if (record != null && record.collapsed) {
            tell(player, Component.translatable("message.matrioshka_tweaks.already_collapsed", boundDimension.toString()), ChatFormatting.RED);
            return;
        }
        if (!claimed && record != null && record.anchor != null) {
            tell(player, otherAnchor(record), ChatFormatting.YELLOW);
            return;
        }
        NumberFormat nf = NumberFormat.getIntegerInstance(Locale.ROOT);
        boolean paid = getBlockState().getValue(AnchorCoreBlock.POWERED);
        Component state;
        if (paid) {
            state = Component.translatable("message.matrioshka_tweaks.status.paid");
        } else if (record == null || !record.started()) {
            state = Component.translatable("message.matrioshka_tweaks.status.not_entered");
        } else {
            state = Component.translatable("message.matrioshka_tweaks.status.unpaid", nf.format(TweaksConfig.ANCHOR_COST_PER_TICK.get()));
        }
        Component msg = Component.translatable("message.matrioshka_tweaks.status", boundDimension.toString(),
            nf.format(energy), nf.format(capacity()), state);
        if (record != null && record.started()) {
            long left = CollapseEvents.ticksLeft(data, record, CollapseData.now(server));
            msg = msg.copy().append(" (" + CollapseEvents.formatTicks(left) + ")");
        }
        tell(player, msg, paid ? ChatFormatting.GREEN : ChatFormatting.YELLOW);
    }

    private static Component otherAnchor(CollapseData.Record record) {
        BlockPos p = record.anchor.pos();
        String where = p.getX() + " " + p.getY() + " " + p.getZ() + " (" + record.anchor.dimension().location() + ")";
        return Component.translatable("message.matrioshka_tweaks.other_anchor", where, record.dimension.toString());
    }

    private static void tell(ServerPlayer player, Component msg, ChatFormatting colour) {
        player.displayClientMessage(msg.copy().withStyle(colour), false);
    }

    /** Called when the block is broken: frees the world's anchor slot and the chunk tickets. */
    public void onBroken() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        releaseTickets(serverLevel);
        // The tickets may also be left from before a restart, so clear by owner too.
        AnchorChunks.set(serverLevel, worldPosition, Math.max(ticketRadius, TweaksConfig.CHUNK_RADIUS.get()), false);
        if (boundDimension != null) {
            CollapseData data = CollapseData.get(serverLevel.getServer());
            CollapseData.Record record = data.get(boundDimension);
            if (record != null && GlobalPos.of(serverLevel.dimension(), worldPosition).equals(record.anchor)) {
                data.setAnchor(record, null);
            }
        }
    }

    // ---- capability and saving ----

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
        if (cap == ForgeCapabilities.ENERGY) {
            return energyCap.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        energyCap.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        energyCap = LazyOptional.of(() -> storage);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (boundDimension != null) {
            tag.putString("Dimension", boundDimension.toString());
        }
        tag.putInt("Energy", energy);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        boundDimension = tag.contains("Dimension") ? ResourceLocation.tryParse(tag.getString("Dimension")) : null;
        energy = Math.max(0, tag.getInt("Energy"));
    }
}
