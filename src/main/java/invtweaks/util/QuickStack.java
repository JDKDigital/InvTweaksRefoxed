package invtweaks.util;

import com.google.common.base.Equivalence;
import invtweaks.InvTweaksMod;
import invtweaks.config.InvTweaksConfig;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class QuickStack {
    private QuickStack() {
    }

    public static void execute(Player player, boolean fromPlayer, boolean moveAll, String screenClass) {
        List<Slot> externalSlots = Sorting.externalSlots(player, screenClass);
        if (externalSlots.isEmpty()) {
            return;
        }
        List<Slot> playerSlots = playerSlots(player);
        List<Slot> sources = fromPlayer ? playerSlots : externalSlots;
        List<Slot> targets = fromPlayer ? externalSlots : playerSlots;

        Set<Equivalence.Wrapper<ItemStack>> present = targets.stream()
                .map(Slot::getItem)
                .filter(stack -> !stack.isEmpty())
                .map(stack -> Utils.STACKABLE.wrap(stack.copy()))
                .collect(Collectors.toSet());
        List<Slot> moving = sources.stream()
                .filter(slot -> slot.hasItem() && slot.mayPickup(player))
                .filter(slot -> moveAll || present.contains(Utils.STACKABLE.wrap(slot.getItem())))
                .toList();
        if (moving.isEmpty()) {
            return;
        }

        if (player instanceof ServerPlayer) {
            List<Slot> touched = Stream.concat(moving.stream(), targets.stream()).distinct().toList();
            List<ItemStack> before = Utils.snapshot(touched);
            moveServer(moving, targets);
            if (Utils.restoreIfChanged(touched, before)) {
                InvTweaksMod.LOGGER.warn("Quick stack for {} in {} would have changed item counts, restored both inventories",
                        player.getName().getString(), player.containerMenu.getClass().getName());
            }
        } else {
            Client.moveByClicks(player, moving, targets);
        }
    }

    static List<Slot> playerSlots(Player player) {
        IntList lockedSlots = Sorting.lockedPlayerSlots(player, InvTweaksConfig.getPlayerRules(player));
        return player.containerMenu.slots.stream()
                .filter(Utils::isPlayerSlot)
                .filter(slot -> 0 <= slot.getSlotIndex() && slot.getSlotIndex() < Inventory.INVENTORY_SIZE)
                .filter(slot -> Collections.binarySearch(lockedSlots, slot.getSlotIndex()) < 0)
                .filter(Slot::isActive)
                .toList();
    }

    private static void moveServer(List<Slot> sources, List<Slot> targets) {
        for (Slot source : sources) {
            ItemStack original = source.getItem();
            ItemStack remaining = original.copy();
            remaining = insertServer(remaining, targets, true);
            remaining = insertServer(remaining, targets, false);
            if (remaining.getCount() != original.getCount()) {
                source.set(remaining.isEmpty() ? ItemStack.EMPTY : remaining);
            }
        }
    }

    private static ItemStack insertServer(ItemStack stack, List<Slot> targets, boolean merge) {
        for (Slot target : targets) {
            if (stack.isEmpty()) {
                break;
            }
            if (merge ? ItemStack.isSameItemSameComponents(target.getItem(), stack) : !target.hasItem()) {
                stack = target.safeInsert(stack);
            }
        }
        return stack;
    }

    static class Client {
        private Client() {
        }

        static void moveByClicks(Player player, List<Slot> sources, List<Slot> targets) {
            MultiPlayerGameMode gameMode = Minecraft.getInstance().gameMode;
            if (gameMode == null || !player.containerMenu.getCarried().isEmpty()) {
                return;
            }
            int containerId = player.containerMenu.containerId;
            for (Slot source : sources) {
                if (!source.hasItem()) {
                    continue;
                }
                gameMode.handleInventoryMouseClick(containerId, source.index, 0, ClickType.PICKUP, player);
                clickInto(player, gameMode, containerId, targets, true);
                clickInto(player, gameMode, containerId, targets, false);
                if (!player.containerMenu.getCarried().isEmpty()) {
                    gameMode.handleInventoryMouseClick(containerId, source.index, 0, ClickType.PICKUP, player);
                }
            }
        }

        private static void clickInto(Player player, MultiPlayerGameMode gameMode, int containerId, List<Slot> targets, boolean merge) {
            for (Slot target : targets) {
                ItemStack carried = player.containerMenu.getCarried();
                if (carried.isEmpty()) {
                    return;
                }
                if (!target.mayPlace(carried)) {
                    continue;
                }
                ItemStack present = target.getItem();
                boolean accepts = merge
                        ? ItemStack.isSameItemSameComponents(present, carried) && present.getCount() < target.getMaxStackSize(carried)
                        : present.isEmpty();
                if (accepts) {
                    gameMode.handleInventoryMouseClick(containerId, target.index, 0, ClickType.PICKUP, player);
                }
            }
        }
    }
}
