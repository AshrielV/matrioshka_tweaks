package matrioshka.tweaks;

import matrioshka.tweaks.anchor.AnchorCoreBlock;
import matrioshka.tweaks.anchor.AnchorCoreBlockEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModRegistry {
    private static final DeferredRegister<Block> BLOCKS =
        DeferredRegister.create(ForgeRegistries.BLOCKS, MatrioshkaTweaks.MODID);
    private static final DeferredRegister<Item> ITEMS =
        DeferredRegister.create(ForgeRegistries.ITEMS, MatrioshkaTweaks.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MatrioshkaTweaks.MODID);

    private static final DeferredRegister<SoundEvent> SOUNDS =
        DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MatrioshkaTweaks.MODID);

    /** Played to everyone in a world from 30 seconds before it collapses. */
    public static final ResourceLocation COLLAPSE_SOUND_ID = new ResourceLocation(MatrioshkaTweaks.MODID, "collapse");
    public static final RegistryObject<SoundEvent> COLLAPSE_SOUND =
        SOUNDS.register("collapse", () -> SoundEvent.createVariableRangeEvent(COLLAPSE_SOUND_ID));

    public static final RegistryObject<Block> ANCHOR_CORE = BLOCKS.register("anchor_core",
        () -> new AnchorCoreBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_PURPLE)
            .strength(50.0F, 1200.0F)
            .requiresCorrectToolForDrops()
            .sound(SoundType.NETHERITE_BLOCK)));

    public static final RegistryObject<Item> ANCHOR_CORE_ITEM = ITEMS.register("anchor_core",
        () -> new BlockItem(ANCHOR_CORE.get(), new Item.Properties()));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<AnchorCoreBlockEntity>> ANCHOR_CORE_BE =
        BLOCK_ENTITIES.register("anchor_core",
            () -> BlockEntityType.Builder.of(AnchorCoreBlockEntity::new, ANCHOR_CORE.get()).build(null));

    private ModRegistry() {}

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        SOUNDS.register(modBus);
    }
}
