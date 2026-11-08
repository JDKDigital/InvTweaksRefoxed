package invtweaks.network;

import invtweaks.InvTweaksMod;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = InvTweaksMod.MODID)
public class NetworkDispatcher {
    private NetworkDispatcher() {
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar(InvTweaksMod.MODID)
                .optional()
                .playToServer(PacketSortInv.TYPE, PacketSortInv.CODEC, PacketSortInv::handle)
                .playToServer(PacketSortOrdered.TYPE, PacketSortOrdered.CODEC, PacketSortOrdered::handle)
                .playToServer(PacketQuickStack.TYPE, PacketQuickStack.CODEC, PacketQuickStack::handle)
                .playToServer(PacketUpdateConfig.TYPE, PacketUpdateConfig.CODEC, PacketUpdateConfig::handle);
    }
}
