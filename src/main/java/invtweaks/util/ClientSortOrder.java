package invtweaks.util;

import com.google.common.base.Equivalence;
import invtweaks.config.InvTweaksConfig;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.SessionSearchTrees;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.CreativeModeTabSearchRegistry;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ClientSortOrder {
    private static Map<Item, Integer> itemRanks = Map.of();
    private static Map<Equivalence.Wrapper<ItemStack>, Integer> stackRanks = Map.of();
    private static Collection<ItemStack> ranksBuiltFrom = null;

    private ClientSortOrder() {
    }

    public static Comparator<ItemStack> comparator() {
        Comparator<ItemStack> byName = Comparator
                .comparing((ItemStack stack) -> stack.getHoverName().getString(), String.CASE_INSENSITIVE_ORDER)
                .thenComparing(Utils.FALLBACK_COMPARATOR);
        return switch (InvTweaksConfig.getSortOrder()) {
            case NAME -> byName;
            case MOD -> Comparator
                    .comparing((ItemStack stack) -> BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace())
                    .thenComparing(byName);
            case CREATIVE -> creativeComparator().thenComparing(byName);
        };
    }

    public static IntList ranks(Player player, boolean isPlayerSort) {
        List<ItemStack> stacks = isPlayerSort
                ? player.getInventory().getNonEquipmentItems()
                : player.containerMenu.slots.stream().map(Slot::getItem).toList();
        Map<Equivalence.Wrapper<ItemStack>, ItemStack> distinct = new LinkedHashMap<>();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) {
                distinct.putIfAbsent(Utils.STACKABLE.wrap(stack.copy()), stack);
            }
        }
        List<Equivalence.Wrapper<ItemStack>> ordered = distinct.keySet().stream()
                .sorted(Comparator.comparing(Equivalence.Wrapper::get, comparator()))
                .toList();
        Map<Equivalence.Wrapper<ItemStack>, Integer> position = new HashMap<>();
        for (int i = 0; i < ordered.size(); i++) {
            position.put(ordered.get(i), i);
        }
        IntList result = new IntArrayList(stacks.size());
        for (ItemStack stack : stacks) {
            result.add(stack.isEmpty() ? -1 : position.getOrDefault(Utils.STACKABLE.wrap(stack), -1));
        }
        return result;
    }

    private static Comparator<ItemStack> creativeComparator() {
        refreshCreativeRanks();
        Map<Item, Integer> items = itemRanks;
        Map<Equivalence.Wrapper<ItemStack>, Integer> exact = stackRanks;
        return Comparator.comparingInt(stack -> {
            Integer rank = exact.get(Utils.STACKABLE.wrap(stack));
            return rank != null ? rank : items.getOrDefault(stack.getItem(), Integer.MAX_VALUE);
        });
    }

    private static void refreshCreativeRanks() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) {
            return;
        }
        HolderLookup.Provider registries = player.level().registryAccess();
        boolean hasPermissions = player.canUseGameMasterBlocks() && minecraft.options.operatorItemsTab().get();
        if (CreativeModeTabs.tryRebuildTabContents(player.connection.enabledFeatures(), hasPermissions, registries)) {
            SessionSearchTrees searchTrees = player.connection.searchTrees();
            CreativeModeTabs.allTabs().stream().filter(CreativeModeTab::hasSearchBar).forEach(tab -> {
                List<ItemStack> list = List.copyOf(tab.getDisplayItems());
                searchTrees.updateCreativeTooltips(registries, list, CreativeModeTabSearchRegistry.getNameSearchKey(tab));
                searchTrees.updateCreativeTags(list, CreativeModeTabSearchRegistry.getTagSearchKey(tab));
            });
        }

        List<CreativeModeTab> categories = CreativeModeTabs.tabs().stream()
                .filter(tab -> tab.getType() == CreativeModeTab.Type.CATEGORY)
                .toList();
        Collection<ItemStack> marker = categories.isEmpty() ? null : categories.get(0).getDisplayItems();
        if (marker == ranksBuiltFrom && !itemRanks.isEmpty()) {
            return;
        }

        Map<Item, Integer> items = new HashMap<>();
        Map<Equivalence.Wrapper<ItemStack>, Integer> exact = new HashMap<>();
        int rank = 0;
        for (CreativeModeTab tab : categories) {
            for (ItemStack stack : tab.getDisplayItems()) {
                items.putIfAbsent(stack.getItem(), rank);
                exact.putIfAbsent(Utils.STACKABLE.wrap(stack.copy()), rank);
                rank++;
            }
        }
        itemRanks = items;
        stackRanks = exact;
        ranksBuiltFrom = marker;
    }
}
