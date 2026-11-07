package invtweaks.test;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = InvTweaksTestMod.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class BotWindow {
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        if (BotClient.ENABLED) {
            event.enqueueWork(BotWindow::minimize);
        }
    }

    private static void minimize() {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.getWindow() != null) {
            GLFW.glfwIconifyWindow(mc.getWindow().getWindow());
        }
    }

    private BotWindow() {
    }
}
