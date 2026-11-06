package invtweaks.network;

import invtweaks.InvTweaksMod;
import invtweaks.util.QuickStack;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record PacketQuickStack(boolean fromPlayer, boolean moveAll, String screenClass) implements CustomPacketPayload {
    public static final Type<PacketQuickStack> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(InvTweaksMod.MODID, "packet_quick_stack"));
    public static final StreamCodec<ByteBuf, PacketQuickStack> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, PacketQuickStack::fromPlayer,
            ByteBufCodecs.BOOL, PacketQuickStack::moveAll,
            ByteBufCodecs.STRING_UTF8, PacketQuickStack::screenClass,
            PacketQuickStack::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PacketQuickStack payload, IPayloadContext context) {
        context.enqueueWork(() -> QuickStack.execute(context.player(), payload.fromPlayer(), payload.moveAll(), payload.screenClass()))
                .exceptionally(e -> {
                    InvTweaksMod.LOGGER.error("Failed to quick stack", e);
                    return null;
                });
    }
}
