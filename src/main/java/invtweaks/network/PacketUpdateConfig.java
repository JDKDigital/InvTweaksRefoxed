package invtweaks.network;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import invtweaks.InvTweaksMod;
import invtweaks.config.Category;
import invtweaks.config.InvTweaksConfig;
import invtweaks.config.Ruleset;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

public record PacketUpdateConfig(
        List<UnmodifiableConfig> cats,
        List<String> rules,
        List<UnmodifiableConfig> contOverrides,
        boolean autoRefill,
        List<String> autoRefillExclude) implements CustomPacketPayload {
    private static final int MAX_STRING = 32767;

    public static final Type<PacketUpdateConfig> TYPE = new Type<>(Identifier.fromNamespaceAndPath(InvTweaksMod.MODID, "packet_update_config"));
    public static final StreamCodec<FriendlyByteBuf, PacketUpdateConfig> CODEC = StreamCodec.of(PacketUpdateConfig::encode, PacketUpdateConfig::decode);

    private static void encode(FriendlyByteBuf buf, PacketUpdateConfig packet) {
        buf.writeVarInt(packet.cats.size());
        for (UnmodifiableConfig cat : packet.cats) {
            buf.writeUtf(cat.getOrElse("name", ""));
            writeStrings(buf, cat.getOrElse("spec", List.of()));
        }
        writeStrings(buf, packet.rules);
        buf.writeVarInt(packet.contOverrides.size());
        for (UnmodifiableConfig override : packet.contOverrides) {
            buf.writeUtf(override.getOrElse("containerClass", ""));
            buf.writeInt(override.getIntOrElse("x", InvTweaksConfig.NO_POS_OVERRIDE));
            buf.writeInt(override.getIntOrElse("y", InvTweaksConfig.NO_POS_OVERRIDE));
            buf.writeUtf(override.getOrElse("sortRange", InvTweaksConfig.NO_SPEC_OVERRIDE));
        }
        buf.writeBoolean(packet.autoRefill);
        writeStrings(buf, packet.autoRefillExclude);
    }

    private static PacketUpdateConfig decode(FriendlyByteBuf buf) {
        List<UnmodifiableConfig> cats = new ArrayList<>();
        int catCount = buf.readVarInt();
        for (int i = 0; i < catCount; ++i) {
            CommentedConfig cat = CommentedConfig.inMemory();
            cat.set("name", buf.readUtf(MAX_STRING));
            cat.set("spec", readStrings(buf));
            cats.add(cat);
        }
        List<String> rules = readStrings(buf);
        List<UnmodifiableConfig> contOverrides = new ArrayList<>();
        int overrideCount = buf.readVarInt();
        for (int i = 0; i < overrideCount; ++i) {
            CommentedConfig override = CommentedConfig.inMemory();
            override.set("containerClass", buf.readUtf(MAX_STRING));
            override.set("x", buf.readInt());
            override.set("y", buf.readInt());
            override.set("sortRange", buf.readUtf(MAX_STRING));
            contOverrides.add(override);
        }
        boolean autoRefill = buf.readBoolean();
        List<String> autoRefillExclude = readStrings(buf);
        return new PacketUpdateConfig(cats, rules, contOverrides, autoRefill, autoRefillExclude);
    }

    private static void writeStrings(FriendlyByteBuf buf, List<String> strings) {
        buf.writeVarInt(strings.size());
        strings.forEach(buf::writeUtf);
    }

    private static List<String> readStrings(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        List<String> strings = new ArrayList<>();
        for (int i = 0; i < count; ++i) {
            strings.add(buf.readUtf(MAX_STRING));
        }
        return strings;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PacketUpdateConfig packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            InvTweaksConfig.setPlayerCats(context.player(), InvTweaksConfig.cfgToCompiledCats(packet.cats));
            InvTweaksConfig.setPlayerRules(context.player(), new Ruleset(packet.rules));
            InvTweaksConfig.setPlayerAutoRefill(context.player(), packet.autoRefill);
            InvTweaksConfig.setPlayerAutoRefillExclude(context.player(), new Category(packet.autoRefillExclude));
            InvTweaksConfig.setPlayerContOverrides(context.player(), InvTweaksConfig.cfgToCompiledContOverrides(packet.contOverrides));
        });
    }
}
