package invtweaks.util;

import com.google.common.base.Equivalence;
import com.google.common.collect.Streams;
import it.unimi.dsi.fastutil.ints.IntArrays;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.items.wrapper.PlayerInvWrapper;
import net.neoforged.neoforge.items.wrapper.PlayerMainInvWrapper;
import net.neoforged.neoforge.transfer.item.PlayerInventoryWrapper;
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public class Utils {
    public static final Equivalence<ItemStack> STACKABLE = new Equivalence<>() {
        @Override
        protected boolean doEquivalent(ItemStack a, ItemStack b) {
            return ItemStack.isSameItemSameComponents(a, b);
        }

        @Override
        protected int doHash(ItemStack stack) {
            return ItemStack.hashItemAndComponents(stack);
        }
    };

    public static final Comparator<ItemStack> FALLBACK_COMPARATOR =
            Comparator.comparing(is -> BuiltInRegistries.ITEM.getKey(is.getItem()));

    public static Map<Equivalence.Wrapper<ItemStack>, Long> totals(Collection<ItemStack> stacks) {
        Map<Equivalence.Wrapper<ItemStack>, Long> result = new HashMap<>();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) {
                result.merge(STACKABLE.wrap(stack.copyWithCount(1)), (long) stack.getCount(), Long::sum);
            }
        }
        return result;
    }

    public static List<ItemStack> snapshot(List<Slot> slots) {
        return slots.stream().map(slot -> slot.getItem().copy()).toList();
    }

    public static boolean restoreIfChanged(List<Slot> slots, List<ItemStack> before) {
        if (totals(before).equals(totals(slots.stream().map(Slot::getItem).toList()))) {
            return false;
        }
        for (int i = 0; i < slots.size(); i++) {
            slots.get(i).set(before.get(i).copy());
        }
        return true;
    }

    public static int gridToPlayerSlot(int row, int col) {
        if (row < 0 || row >= 4 || col < 0 || col >= 9) {
            throw new IllegalArgumentException("Invalid coordinates (" + row + ", " + col + ")");
        }
        return ((row + 1) % 4) * 9 + col;
    }

    public static int gridRowToInt(String str) {
        if (str.length() != 1 || str.charAt(0) < 'A' || str.charAt(0) > 'D') {
            throw new IllegalArgumentException("Invalid grid row: " + str);
        }
        return str.charAt(0) - 'A';
    }

    public static int gridColToInt(String str) {
        if (str.length() != 1 || str.charAt(0) < '1' || str.charAt(0) > '9') {
            throw new IllegalArgumentException("Invalid grid column: " + str);
        }
        return str.charAt(0) - '1';
    }

    public static int[] gridSpecToSlots(String str, boolean global) {
        if (str.endsWith("rv")) {
            return gridSpecToSlots(str.substring(0, str.length() - 2) + "vr", global);
        }
        if (str.endsWith("r")) {
            return IntArrays.reverse(gridSpecToSlots(str.substring(0, str.length() - 1), global));
        }
        boolean vertical = false;
        if (str.endsWith("v")) {
            vertical = true;
            str = str.substring(0, str.length() - 1);
        }
        String[] parts = str.split("-");
        if (parts.length == 1) {
            if (str.length() == 1) {
                try {
                    int row = gridRowToInt(str);
                    if (global) return gridSpecToSlots("A1-D9", false);
                    return IntStream.rangeClosed(0, 8).map(col -> gridToPlayerSlot(row, col)).toArray();
                } catch (IllegalArgumentException e) {
                    int col = gridColToInt(str);
                    if (global) return gridSpecToSlots("D1-A9v", false);
                    return directedRangeInclusive(3, 0).map(row -> gridToPlayerSlot(row, col)).toArray();
                }
            } else if (str.length() == 2) {
                if (global) return gridSpecToSlots("A1-D9", false);
                return new int[]{
                        gridToPlayerSlot(gridRowToInt(str.substring(0, 1)), gridColToInt(str.substring(1, 2)))
                };
            } else {
                throw new IllegalArgumentException("Bad grid spec: " + str);
            }
        } else if (parts.length == 2) {
            if (parts[0].length() == 2 && parts[1].length() == 2) {
                int row0 = gridRowToInt(parts[0].substring(0, 1));
                int col0 = gridColToInt(parts[0].substring(1, 2));
                int row1 = gridRowToInt(parts[1].substring(0, 1));
                int col1 = gridColToInt(parts[1].substring(1, 2));

                if (global) {
                    if (row0 > row1) {
                        row0 = 3;
                        row1 = 0;
                    } else {
                        row0 = 0;
                        row1 = 3;
                    }
                    if (col0 > col1) {
                        col0 = 8;
                        col1 = 0;
                    } else {
                        col0 = 0;
                        col1 = 8;
                    }
                }

                int _row0 = row0, _row1 = row1, _col0 = col0, _col1 = col1;

                if (vertical) {
                    return directedRangeInclusive(col0, col1)
                            .flatMap(
                                    col ->
                                            directedRangeInclusive(_row0, _row1).map(row -> gridToPlayerSlot(row, col)))
                            .toArray();
                } else {
                    return directedRangeInclusive(row0, row1)
                            .flatMap(
                                    row ->
                                            directedRangeInclusive(_col0, _col1).map(col -> gridToPlayerSlot(row, col)))
                            .toArray();
                }
            } else {
                throw new IllegalArgumentException("Bad grid spec: " + str);
            }
        } else {
            throw new IllegalArgumentException("Bad grid spec: " + str);
        }
    }

    public static IntStream directedRangeInclusive(int start, int end) {
        return IntStream.iterate(start, v -> (start > end ? v - 1 : v + 1))
                .limit(Math.abs(end - start) + 1);
    }

    public static Map<Equivalence.Wrapper<ItemStack>, Set<Slot>> gatheredSlots(Iterable<Slot> iterable) {
        return Streams.stream(iterable)
                .collect(Collectors.groupingBy(
                        slot -> STACKABLE.wrap(slot.getItem().copy()),
                        LinkedHashMap::new,
                        Collectors.toCollection(ObjectLinkedOpenHashSet::new)));
    }

    public static List<ItemStack> condensed(Iterable<ItemStack> iterable) {
        Map<Equivalence.Wrapper<ItemStack>, List<ItemStack>> byType = Streams.stream(iterable)
                .collect(Collectors.groupingBy(STACKABLE::wrap, LinkedHashMap::new, Collectors.toList()));
        List<ItemStack> result = new ArrayList<>();
        for (List<ItemStack> group : byType.values()) {
            ItemStack open = ItemStack.EMPTY;
            for (ItemStack stack : group) {
                ItemStack remaining = stack.copy();
                if (!open.isEmpty()) {
                    int moved = Math.min(remaining.getCount(), open.getMaxStackSize() - open.getCount());
                    open.grow(moved);
                    remaining.shrink(moved);
                }
                while (!remaining.isEmpty()) {
                    open = remaining.split(remaining.getMaxStackSize());
                    result.add(open);
                }
            }
        }
        return result;
    }

    public static boolean isPlayerSlot(Slot slot) {
        if (slot.container instanceof Inventory) {
            return true;
        }
        if (slot instanceof ResourceHandlerSlot resourceSlot) {
            return resourceSlot.getResourceHandler() instanceof PlayerInventoryWrapper;
        }
        if (slot instanceof SlotItemHandler handlerSlot) {
            IItemHandler handler = handlerSlot.getItemHandler();
            return handler instanceof PlayerMainInvWrapper
                    || handler instanceof PlayerInvWrapper
                    || (handler instanceof InvWrapper invWrapper && invWrapper.getInv() instanceof Inventory);
        }
        return false;
    }
}
