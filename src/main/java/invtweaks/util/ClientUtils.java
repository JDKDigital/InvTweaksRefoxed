package invtweaks.util;

import invtweaks.network.PacketSortInv;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;

public class ClientUtils {
    private ClientUtils() {
        // nothing to do
    }

    public static Player safeGetPlayer() {
        return Minecraft.getInstance().player;
    }

    public static boolean serverConnectionExists() {
        return serverHasChannel(PacketSortInv.TYPE);
    }

    public static boolean isQuickStackAllDown() {
        return Screen.hasShiftDown();
    }

    public static boolean serverHasChannel(CustomPacketPayload.Type<?> type) {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.connection.hasChannel(type);
    }
}
