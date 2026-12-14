package matrioshka.tweaks.compat.jade;

import matrioshka.tweaks.anchor.AnchorCoreBlock;
import matrioshka.tweaks.anchor.AnchorCoreBlockEntity;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/** Found by Jade's own annotation scan, so nothing loads it when Jade is absent. */
@WailaPlugin
public class AnchorJadePlugin implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(AnchorInputProvider.INSTANCE, AnchorCoreBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(AnchorInputProvider.INSTANCE, AnchorCoreBlock.class);
    }
}
