package invtweaks.test;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = InvTweaksTestMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class TestLink {
    public record Step(int seq, String command) implements CustomPacketPayload {
        public static final Type<Step> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(InvTweaksTestMod.MODID, "test_step"));
        public static final StreamCodec<ByteBuf, Step> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Step::seq, ByteBufCodecs.STRING_UTF8, Step::command, Step::new);

        @Override
        public Type<Step> type() {
            return TYPE;
        }
    }

    public record Ack(int seq) implements CustomPacketPayload {
        public static final Type<Ack> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(InvTweaksTestMod.MODID, "test_ack"));
        public static final StreamCodec<ByteBuf, Ack> CODEC = ByteBufCodecs.VAR_INT.map(Ack::new, Ack::seq);

        @Override
        public Type<Ack> type() {
            return TYPE;
        }
    }

    private static volatile int acked;

    @SubscribeEvent
    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("test")
                .optional()
                .playToServer(Step.TYPE, Step.CODEC, (step, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), step.command());
                        PacketDistributor.sendToPlayer(player, new Ack(step.seq()));
                    }
                })
                .playToClient(Ack.TYPE, Ack.CODEC, (ack, context) -> acked = ack.seq());
    }

    public static int acked() {
        return acked;
    }

    private TestLink() {
    }
}
