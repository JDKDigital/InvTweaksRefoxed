package invtweaks.util;

import com.google.common.base.Equivalence;
import com.google.common.collect.BiMap;
import com.google.common.collect.HashBiMap;
import invtweaks.InvTweaksMod;
import invtweaks.config.Category;
import invtweaks.config.ContOverride;
import invtweaks.config.InvTweaksConfig;
import invtweaks.config.Ruleset;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot;

import javax.annotation.Nullable;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public class Sorting {
    private Sorting() {
    }

    public static void executeSort(Player player, boolean isPlayerSort, String screenClass, Comparator<ItemStack> order) {
        if (InvTweaksConfig.isDebugEnabled()) {
            InvTweaksMod.LOGGER.debug("Sorting {} in screen {}", isPlayerSort ? "player inventory" : "container", screenClass);
        }
        if (isPlayerSort) {
            Map<String, Category> cats = InvTweaksConfig.getPlayerCats(player);
            Ruleset rules = InvTweaksConfig.getPlayerRules(player);
            IntList lockedSlots = lockedPlayerSlots(player, rules);
            if (player instanceof ServerPlayer serverPlayer) {
                playerSortServer(serverPlayer, cats, rules, lockedSlots, order);
            } else {
                playerSortClient(player, cats, rules, lockedSlots, order);
            }
        } else {
            List<Slot> validSlots = externalSlots(player, screenClass);
            if (validSlots.isEmpty()) {
                return;
            }
            if (player instanceof ServerPlayer serverPlayer) {
                inventorySortServer(serverPlayer, validSlots, order);
            } else {
                inventorySortClient(player, validSlots, order);
            }
        }
    }

    public static Comparator<ItemStack> orderFromRanks(Player player, boolean isPlayerSort, List<Integer> ranks) {
        List<ItemStack> stacks = isPlayerSort
                ? player.getInventory().getNonEquipmentItems()
                : player.containerMenu.slots.stream().map(Slot::getItem).toList();
        Map<Equivalence.Wrapper<ItemStack>, Integer> rankOf = new HashMap<>();
        for (int i = 0; i < Math.min(stacks.size(), ranks.size()); i++) {
            ItemStack stack = stacks.get(i);
            int rank = ranks.get(i);
            if (!stack.isEmpty() && rank >= 0) {
                rankOf.merge(Utils.STACKABLE.wrap(stack.copy()), rank, Math::min);
            }
        }
        return Comparator.<ItemStack>comparingInt(stack -> rankOf.getOrDefault(Utils.STACKABLE.wrap(stack), Integer.MAX_VALUE))
                .thenComparing(Utils.FALLBACK_COMPARATOR);
    }

    public static IntList lockedPlayerSlots(Player player, Ruleset rules) {
        IntList lockedSlots = rules.sortedSlots("/LOCKED", "/FROZEN");
        player.containerMenu.slots.stream()
                .filter(slot -> Utils.isPlayerSlot(slot) && slot.hasItem() && !slot.mayPickup(player))
                .mapToInt(Slot::getSlotIndex)
                .forEach(lockedSlots::add);
        lockedSlots.sort(null);
        return lockedSlots;
    }

    public static boolean isLocked(IntList lockedSlots, int index) {
        return Collections.binarySearch(lockedSlots, index) >= 0;
    }

    private static IntList unlocked(IntList slots, IntList lockedSlots) {
        IntList result = new IntArrayList(slots.size());
        for (int i = 0; i < slots.size(); i++) {
            int index = slots.getInt(i);
            if (!isLocked(lockedSlots, index)) {
                result.add(index);
            }
        }
        return result;
    }

    public static List<Slot> externalSlots(Player player, String screenClass) {
        AbstractContainerMenu cont = player.containerMenu;
        if (cont == player.inventoryMenu) {
            return List.of();
        }
        ContOverride override = InvTweaksConfig.getPlayerContOverride(player, screenClass, cont.getClass().getName());
        if (override != null && override.isSortDisabled()) {
            return List.of();
        }
        IntList sortRange = override != null ? override.getSortRange() : null;
        return (sortRange != null
                ? sortRange.intStream().filter(idx -> 0 <= idx && idx < cont.slots.size()).mapToObj(cont.slots::get)
                : cont.slots.stream())
                .filter(slot -> isSortableContainerSlot(slot) && !Utils.isPlayerSlot(slot))
                .filter(slot -> slot.isActive() && slot.mayPickup(player) && (slot.mayPlace(slot.getItem()) || !slot.hasItem()))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private static boolean isSortableContainerSlot(Slot slot) {
        if (slot instanceof ResourceHandlerSlot) {
            return true;
        }
        if (slot instanceof SlotItemHandler handlerSlot) {
            return handlerSlot.getItemHandler() instanceof IItemHandlerModifiable;
        }
        return slot.container.getContainerSize() > 0;
    }

    public static void playerSortClient(Player player, Map<String, Category> cats, Ruleset rules, IntList lockedSlots, Comparator<ItemStack> order) {
        Inventory inv = player.getInventory();
        MultiPlayerGameMode gameMode = Minecraft.getInstance().gameMode;
        if (gameMode == null) {
            return;
        }
        Int2ObjectMap<Slot> indexToSlot = player.containerMenu.slots.stream()
                .filter(Utils::isPlayerSlot)
                .filter(slot -> 0 <= slot.getSlotIndex() && slot.getSlotIndex() < Inventory.INVENTORY_SIZE)
                .collect(Collectors.toMap(Slot::getSlotIndex, Function.identity(), (u, v) -> u, Int2ObjectOpenHashMap::new));

        Map<Equivalence.Wrapper<ItemStack>, Set<Slot>> gatheredSlots = Utils.gatheredSlots(() ->
                IntStream.range(0, inv.getNonEquipmentItems().size())
                        .filter(idx -> !isLocked(lockedSlots, idx) && !inv.getNonEquipmentItems().get(idx).isEmpty())
                        .mapToObj(indexToSlot::get)
                        .filter(slot -> slot != null && slot.hasItem())
                        .iterator());
        List<Equivalence.Wrapper<ItemStack>> stackWs = new ArrayList<>(gatheredSlots.keySet());
        stackWs.sort(Comparator.comparing(Equivalence.Wrapper::get, order));

        for (Map.Entry<String, Category> ent : cats.entrySet()) {
            List<Slot> targets = unlocked(rules.slots(ent.getKey()), lockedSlots).intStream()
                    .mapToObj(indexToSlot::get)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toCollection(ArrayList::new));
            processCategoryClient(player, gameMode, gatheredSlots, stackWs, ent.getValue(), targets.listIterator());
        }

        List<Slot> fallback = rules.fallbackSlots().intStream()
                .filter(idx -> !isLocked(lockedSlots, idx))
                .distinct()
                .mapToObj(indexToSlot::get)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(ArrayList::new));
        processCategoryClient(player, gameMode, gatheredSlots, stackWs, null, fallback.listIterator());
    }

    public static void playerSortServer(ServerPlayer player, Map<String, Category> cats, Ruleset rules, IntList lockedSlots, Comparator<ItemStack> order) {
        List<ItemStack> items = player.getInventory().getNonEquipmentItems();
        List<ItemStack> before = items.stream().map(ItemStack::copy).toList();

        List<ItemStack> stacks = Utils.condensed(() -> IntStream.range(0, items.size())
                .filter(idx -> !isLocked(lockedSlots, idx))
                .mapToObj(items::get)
                .filter(stack -> !stack.isEmpty())
                .iterator());
        stacks.sort(order);
        stacks = new LinkedList<>(stacks);

        for (int i = 0; i < items.size(); ++i) {
            if (!isLocked(lockedSlots, i)) {
                items.set(i, ItemStack.EMPTY);
            }
        }

        for (Map.Entry<String, Category> ent : cats.entrySet()) {
            Category cat = ent.getValue();
            IntList targets = unlocked(rules.slots(ent.getKey()), lockedSlots);
            List<ItemStack> matching = new ArrayList<>();
            Iterator<ItemStack> it = stacks.iterator();
            while (it.hasNext() && matching.size() < targets.size()) {
                ItemStack stack = it.next();
                if (cat.checkStack(stack) >= 0) {
                    matching.add(stack);
                    it.remove();
                }
            }
            matching.sort(Comparator.comparingInt(cat::checkStack));
            for (int i = 0; i < matching.size(); i++) {
                items.set(targets.getInt(i), matching.get(i));
            }
        }

        for (int idx : rules.fallbackSlots()) {
            if (stacks.isEmpty()) {
                break;
            }
            if (!isLocked(lockedSlots, idx) && items.get(idx).isEmpty()) {
                items.set(idx, stacks.removeFirst());
            }
        }

        if (!Utils.totals(before).equals(Utils.totals(items))) {
            for (int i = 0; i < before.size(); i++) {
                items.set(i, before.get(i).copy());
            }
            InvTweaksMod.LOGGER.warn("Player sort for {} would have changed item counts, restored the inventory", player.getName().getString());
        }
    }

    public static void inventorySortClient(Player player, List<Slot> validSlots, Comparator<ItemStack> order) {
        MultiPlayerGameMode gameMode = Minecraft.getInstance().gameMode;
        if (gameMode == null) {
            return;
        }
        Map<Equivalence.Wrapper<ItemStack>, Set<Slot>> gatheredSlots = Utils.gatheredSlots(() -> validSlots.stream()
                .filter(Slot::hasItem)
                .iterator());
        List<Equivalence.Wrapper<ItemStack>> stackWs = new ArrayList<>(gatheredSlots.keySet());
        stackWs.sort(Comparator.comparing(Equivalence.Wrapper::get, order));

        ListIterator<Slot> toIt = validSlots.listIterator();
        for (Equivalence.Wrapper<ItemStack> stackW : stackWs) {
            BiMap<Slot, Slot> displaced = HashBiMap.create();
            pushToSlots(player, gameMode, gatheredSlots.get(stackW).iterator(), toIt, displaced);
            applyDisplaced(gatheredSlots, displaced);
        }
    }

    public static void inventorySortServer(ServerPlayer serverPlayer, List<Slot> validSlots, Comparator<ItemStack> order) {
        List<ItemStack> stacks = Utils.condensed(() -> validSlots.stream()
                .map(Slot::getItem)
                .filter(stack -> !stack.isEmpty())
                .iterator());
        stacks.sort(order);

        List<Placement> placements = new ArrayList<>();
        Iterator<Slot> slotIt = validSlots.iterator();
        for (ItemStack stack : stacks) {
            ItemStack remaining = stack.copy();
            while (!remaining.isEmpty()) {
                Slot slot = nextAcceptingSlot(slotIt, remaining);
                if (slot == null) {
                    return;
                }
                placements.add(new Placement(slot, remaining.split(slot.getMaxStackSize(remaining))));
            }
        }

        List<ItemStack> before = Utils.snapshot(validSlots);
        validSlots.forEach(slot -> slot.set(ItemStack.EMPTY));
        placements.forEach(placement -> placement.slot().set(placement.stack()));
        if (Utils.restoreIfChanged(validSlots, before)) {
            InvTweaksMod.LOGGER.warn("Container sort for {} in {} would have changed item counts, restored the container",
                    serverPlayer.getName().getString(), serverPlayer.containerMenu.getClass().getName());
        }
    }

    private record Placement(Slot slot, ItemStack stack) {
    }

    private static @Nullable Slot nextAcceptingSlot(Iterator<Slot> slotIt, ItemStack stack) {
        while (slotIt.hasNext()) {
            Slot slot = slotIt.next();
            if (slot.mayPlace(stack) && slot.getMaxStackSize(stack) > 0) {
                return slot;
            }
        }
        return null;
    }

    private static void processCategoryClient(
            Player player,
            MultiPlayerGameMode gameMode,
            Map<Equivalence.Wrapper<ItemStack>, Set<Slot>> gatheredSlots,
            List<Equivalence.Wrapper<ItemStack>> stackWs,
            @Nullable Category cat,
            ListIterator<Slot> toIt) {
        List<Equivalence.Wrapper<ItemStack>> categoryStacks = cat == null
                ? new ArrayList<>(stackWs)
                : stackWs.stream()
                .filter(stackW -> cat.checkStack(stackW.get()) >= 0)
                .sorted(Comparator.comparingInt(stackW -> cat.checkStack(stackW.get())))
                .collect(Collectors.toCollection(ArrayList::new));

        for (Equivalence.Wrapper<ItemStack> stackW : categoryStacks) {
            BiMap<Slot, Slot> displaced = HashBiMap.create();
            pushToSlots(player, gameMode, gatheredSlots.get(stackW).iterator(), toIt, displaced);
            applyDisplaced(gatheredSlots, displaced);
        }
        stackWs.removeIf(stackW -> gatheredSlots.get(stackW).isEmpty());
        gatheredSlots.values().removeIf(Set::isEmpty);
    }

    private static void applyDisplaced(Map<Equivalence.Wrapper<ItemStack>, Set<Slot>> gatheredSlots, BiMap<Slot, Slot> displaced) {
        for (Map.Entry<Slot, Slot> pair : displaced.entrySet()) {
            Set<Slot> slots = gatheredSlots.get(Utils.STACKABLE.wrap(pair.getValue().getItem()));
            slots.remove(pair.getKey());
            slots.add(pair.getValue());
        }
    }

    private static boolean isFull(Slot slot) {
        return slot.getItem().getCount() >= Math.min(slot.getMaxStackSize(), slot.getItem().getMaxStackSize());
    }

    private static void pushToSlots(Player player, MultiPlayerGameMode gameMode, Iterator<Slot> originIt, ListIterator<Slot> destinationIt, BiMap<Slot, Slot> displaced) {
        if (!destinationIt.hasNext()) {
            return;
        }
        int containerId = player.containerMenu.containerId;
        while (originIt.hasNext()) {
            Slot originSlot = originIt.next();
            gameMode.handleContainerInput(containerId, originSlot.index, 0, ContainerInput.PICKUP, player);

            Slot destinationSlot = null;
            while (destinationIt.hasNext()) {
                if (destinationIt.hasPrevious()) {
                    Slot previous = destinationIt.previous();
                    boolean canTopUp = !isFull(previous) && Utils.STACKABLE.equivalent(previous.getItem(), player.containerMenu.getCarried());
                    if (!canTopUp) {
                        destinationIt.next();
                    }
                }
                destinationSlot = destinationIt.next();
                gameMode.handleContainerInput(containerId, destinationSlot.index, 0, ContainerInput.PICKUP, player);

                ItemStack carried = player.containerMenu.getCarried();
                if (carried.isEmpty()) {
                    break;
                }
                if (Utils.STACKABLE.equivalent(destinationSlot.getItem(), carried)) {
                    continue;
                }
                gameMode.handleContainerInput(containerId, originSlot.index, 0, ContainerInput.PICKUP, player);
                if (originSlot.hasItem() && !ItemStack.isSameItemSameComponents(originSlot.getItem(), destinationSlot.getItem())) {
                    displaced.put(destinationSlot, originSlot);
                    break;
                }
            }
            if (!destinationIt.hasNext() && destinationSlot != null && isFull(destinationSlot)) {
                break;
            }
        }
    }
}
