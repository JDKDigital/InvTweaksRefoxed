package invtweaks.network;

import invtweaks.InvTweaksMod;
import invtweaks.util.Sorting;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

public record PacketSortOrdered(boolean isPlayer, String screenClass, List<Integer> ranks) implements CustomPacketPayload {
    private static final int MAX_RANKS = 4096;

    public static final Type<PacketSortOrdered> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(InvTweaksMod.MODID, "packet_sort_ordered"));
    public static final StreamCodec<ByteBuf, PacketSortOrdered> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, PacketSortOrdered::isPlayer,
            ByteBufCodecs.STRING_UTF8, PacketSortOrdered::screenClass,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(MAX_RANKS)), PacketSortOrdered::ranks,
            PacketSortOrdered::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PacketSortOrdered payload, IPayloadContext context) {
        context.enqueueWork(() -> Sorting.executeSort(
                        context.player(),
                        payload.isPlayer(),
                        payload.screenClass(),
                        Sorting.orderFromRanks(context.player(), payload.isPlayer(), payload.ranks())))
                .exceptionally(e -> {
                    InvTweaksMod.LOGGER.error("Failed to sort inventory", e);
                    return null;
                });
    }
}
