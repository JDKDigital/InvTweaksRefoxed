package invtweaks.test;

import com.mojang.blaze3d.platform.InputConstants;
import invtweaks.config.InvTweaksConfig;
import invtweaks.config.SortOrder;
import invtweaks.gui.InvTweaksButtonQuickStack;
import invtweaks.gui.InvTweaksButtonSort;
import invtweaks.util.ClientUtils;
import invtweaks.util.ThrowAll;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.CreativeModeTabSearchRegistry;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

@EventBusSubscriber(modid = InvTweaksTestMod.MODID, value = Dist.CLIENT)
public final class BotClient {
    static final boolean ENABLED = Boolean.getBoolean("ittest.bot");
    private static final KeyEvent PRESS = new KeyEvent(InputConstants.KEY_RETURN, 0, 0, false);
    private static final boolean CLIENT_ONLY = Boolean.getBoolean("ittest.clientOnly");
    private static final int JOIN_TICKS = 100;
    private static final int ANSWER_TICKS = 1200;
    private static final int AWAIT_TICKS = 200;

    private interface Action {
        boolean run(Minecraft mc, LocalPlayer player);
    }

    private record Step(int delay, Action action, String scenario) {
    }

    private static List<Step> plan;
    private static int index;
    private static int wait = JOIN_TICKS;
    private static int sent;
    private static int waited;
    private static int awaited;

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (!ENABLED) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.getConnection() == null) {
            if (plan != null) {
                mc.stop();
            }
            return;
        }
        if (TestLink.acked() < sent) {
            if (++waited > ANSWER_TICKS) {
                InvTweaksTestMod.LOGGER.error("ITTEST the server did not answer step {} within {} ticks; stopping", sent, ANSWER_TICKS);
                mc.stop();
            }
            return;
        }
        waited = 0;
        if (wait > 0) {
            wait--;
            return;
        }
        if (plan == null) {
            plan = plan();
        }
        if (index >= plan.size()) {
            return;
        }
        Step step = plan.get(index);
        if (step.action().run(mc, player)) {
            index++;
            awaited = 0;
            wait = step.delay();
        } else if (++awaited > AWAIT_TICKS) {
            command("ittest client " + step.scenario() + " fail timed out at plan step " + index);
            index++;
            awaited = 0;
        }
    }

    private static List<Step> plan() {
        List<Step> steps = new ArrayList<>();
        steps.add(command("ittest prepare", 5));
        steps.add(new Step(5, (mc, player) -> {
            boolean serverHasMod = ClientUtils.serverConnectionExists();
            String outcome = serverHasMod == !CLIENT_ONLY ? "pass" : "fail";
            command("ittest client server_mod " + outcome + " server has InvTweaks: " + serverHasMod);
            return true;
        }, "server_mod"));
        containerSort(steps, "sort_name", SortOrder.NAME);
        if (TestCommands.hasModdedItems()) {
            containerSort(steps, "sort_mod", SortOrder.MOD);
        } else {
            steps.add(command("ittest client sort_mod info skipped, Laser IO and Refined Storage are not loaded", 5));
        }
        steps.add(new Step(5, (mc, player) -> reportSearch(player, "creative_search_before", true), "creative_search_before"));
        containerSort(steps, "sort_creative", SortOrder.CREATIVE);
        steps.add(new Step(5, (mc, player) -> reportSearch(player, "creative_search", false), "creative_search"));
        if (!CLIENT_ONLY) {
            containerSort(steps, "guard", SortOrder.NAME);
        }

        steps.add(command("ittest setup quick_stack", 10));
        steps.add(new Step(10, awaitScreen(screen -> screen instanceof AbstractContainerScreen<?> && !(screen instanceof InventoryScreen)), "quick_stack"));
        steps.add(new Step(20, pressQuickStack(true), "quick_stack"));
        steps.add(command("ittest verify quick_stack", 5));

        if (TestCommands.hasLaserIO()) {
            steps.add(command("ittest setup laserio_player_sort", 10));
            steps.add(new Step(10, awaitScreen(screen -> screen.getClass().getName().startsWith("com.direwolf20.laserio")), "laserio_player_sort"));
            steps.add(new Step(20, pressSort(true), "laserio_player_sort"));
            steps.add(command("ittest verify laserio_player_sort", 5));
        } else {
            steps.add(command("ittest client laserio_player_sort info skipped, Laser IO is not loaded", 5));
        }

        steps.add(command("ittest setup throw_all", 15));
        steps.add(new Step(15, BotClient::throwAll, "throw_all"));
        steps.add(command("ittest verify throw_all", 5));

        if (!CLIENT_ONLY) {
            refill(steps, "refill", List.of());
            refill(steps, "refill_exclude", List.of("minecraft:snowball"));
        }

        steps.add(command("ittest summary", 10));
        steps.add(command("ittest stop", 40));
        steps.add(new Step(0, (mc, player) -> {
            mc.stop();
            return true;
        }, "stop"));
        return steps;
    }

    private static void containerSort(List<Step> steps, String name, SortOrder order) {
        steps.add(new Step(0, (mc, player) -> {
            InvTweaksConfig.setSortOrder(order);
            return true;
        }, name));
        steps.add(command("ittest setup " + name, 10));
        steps.add(new Step(10, awaitScreen(screen -> screen instanceof AbstractContainerScreen<?> && !(screen instanceof InventoryScreen)), name));
        steps.add(new Step(20, pressSort(false), name));
        steps.add(command("ittest verify " + name, 5));
    }

    private static void refill(List<Step> steps, String name, List<String> exclude) {
        steps.add(new Step(10, (mc, player) -> {
            InvTweaksConfig.setAutoRefillExclude(exclude);
            return true;
        }, name));
        steps.add(command("ittest setup " + name, 15));
        steps.add(new Step(15, BotClient::useHeldItem, name));
        steps.add(command("ittest verify " + name, 5));
    }

    private static boolean useHeldItem(Minecraft mc, LocalPlayer player) {
        if (mc.gui.screen() != null || mc.gameMode == null || !player.getMainHandItem().is(Items.SNOWBALL)) {
            return false;
        }
        mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
        return true;
    }

    private static Action awaitScreen(Predicate<Screen> test) {
        return (mc, player) -> mc.gui.screen() != null && test.test(mc.gui.screen());
    }

    private static Action pressSort(boolean playerSide) {
        return (mc, player) -> {
            if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> screen)) {
                return false;
            }
            List<InvTweaksButtonSort> buttons = screen.children().stream()
                    .flatMap(child -> child instanceof InvTweaksButtonSort button ? Stream.of(button) : Stream.empty())
                    .sorted(Comparator.comparingInt(InvTweaksButtonSort::getY))
                    .toList();
            if (buttons.isEmpty()) {
                return false;
            }
            (playerSide ? buttons.get(buttons.size() - 1) : buttons.get(0)).onPress(PRESS);
            return true;
        };
    }

    private static Action pressQuickStack(boolean towardsContainer) {
        return (mc, player) -> {
            if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> screen)) {
                return false;
            }
            return screen.children().stream()
                    .flatMap(child -> child instanceof InvTweaksButtonQuickStack button ? Stream.of(button) : Stream.empty())
                    .filter(button -> button.isTowardsContainer() == towardsContainer)
                    .findFirst()
                    .map(button -> {
                        button.onPress(PRESS);
                        return true;
                    })
                    .orElse(false);
        };
    }

    private static boolean throwAll(Minecraft mc, LocalPlayer player) {
        if (mc.gui.screen() != null) {
            return false;
        }
        Slot slot = player.inventoryMenu.slots.stream()
                .filter(candidate -> candidate.container == player.getInventory() && candidate.getContainerSlot() == 9)
                .findFirst()
                .orElse(null);
        if (slot == null || !slot.hasItem()) {
            return false;
        }
        return ThrowAll.execute(player, slot, InventoryScreen.class.getName());
    }

    private static boolean reportSearch(LocalPlayer player, String name, boolean baseline) {
        List<ItemStack> hits = player.connection.searchTrees()
                .creativeNameSearch(CreativeModeTabSearchRegistry.getNameSearchKey(CreativeModeTabs.searchTab()))
                .search("diamond");
        if (baseline) {
            command("ittest client " + name + " info " + hits.size() + " search results before any creative sort");
        } else {
            command("ittest client " + name + (hits.isEmpty() ? " fail no search results for diamond" : " pass " + hits.size() + " search results for diamond"));
        }
        return true;
    }

    private static Step command(String command, int wait) {
        return new Step(wait, (mc, player) -> {
            command(command);
            return true;
        }, "command");
    }

    private static void command(String command) {
        ClientPacketDistributor.sendToServer(new TestLink.Step(++sent, command));
    }

    private BotClient() {
    }
}
