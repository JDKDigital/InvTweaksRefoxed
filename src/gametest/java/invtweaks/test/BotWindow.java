package invtweaks.test;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = InvTweaksTestMod.MODID, value = Dist.CLIENT)
public final class BotWindow {
    private static boolean minimized;

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!BotClient.ENABLED || minimized) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.getWindow() != null) {
            GLFW.glfwIconifyWindow(mc.getWindow().handle());
            minimized = true;
        }
    }

    private BotWindow() {
    }
}
