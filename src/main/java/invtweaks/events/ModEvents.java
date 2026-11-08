package invtweaks.events;

import invtweaks.InvTweaksMod;
import invtweaks.config.ContOverride;
import invtweaks.config.InvTweaksConfig;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.InterModProcessEvent;

@EventBusSubscriber(modid = InvTweaksMod.MODID)
public class ModEvents {
    private ModEvents() {
    }

    @SubscribeEvent
    public static void interModProcess(InterModProcessEvent event) {
        event.getIMCStream(InvTweaksMod.IMS_METHOD_BLACKLIST::equals).forEach(message -> {
            String screenClass = String.valueOf(message.messageSupplier().get());
            InvTweaksMod.LOGGER.debug("Adding blacklist from {} for {}", message.senderModId(), screenClass);
            InvTweaksConfig.IMS_CONT_OVERRIDES.put(screenClass, new ContOverride(InvTweaksConfig.NO_POS_OVERRIDE, InvTweaksConfig.NO_POS_OVERRIDE, ""));
        });
    }
}
