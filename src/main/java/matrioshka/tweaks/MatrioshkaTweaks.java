package matrioshka.tweaks;

import com.mojang.logging.LogUtils;
import matrioshka.tweaks.collapse.CollapseDamage;
import matrioshka.tweaks.collapse.CollapseEvents;
import matrioshka.tweaks.collapse.Stabilizer;
import matrioshka.tweaks.pipegas.GasJars;
import matrioshka.tweaks.spill.PlayerSpill;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(MatrioshkaTweaks.MODID)
public class MatrioshkaTweaks {
    public static final String MODID = "matrioshka_tweaks";
    public static final Logger LOGGER = LogUtils.getLogger();

    public MatrioshkaTweaks() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModRegistry.register(modBus);
        modBus.addListener(MatrioshkaTweaks::addToCreativeTab);
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, TweaksConfig.SPEC);
        MinecraftForge.EVENT_BUS.register(CollapseEvents.class);
        MinecraftForge.EVENT_BUS.register(Stabilizer.class);
        MinecraftForge.EVENT_BUS.register(CollapseDamage.class);
        MinecraftForge.EVENT_BUS.register(PlayerSpill.class);
        MinecraftForge.EVENT_BUS.register(GasJars.class);
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(ModRegistry.ANCHOR_CORE_ITEM);
        }
    }
}
