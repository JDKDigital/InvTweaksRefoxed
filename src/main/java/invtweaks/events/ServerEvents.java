package invtweaks.events;

import invtweaks.InvTweaksMod;
import invtweaks.config.InvTweaksConfig;
import invtweaks.util.Sorting;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = InvTweaksMod.MODID)
public class ServerEvents {
    private ServerEvents() {
    }

    private static final List<TagKey<Item>> TOOL_TAGS = List.of(ItemTags.SWORDS, ItemTags.PICKAXES, ItemTags.AXES, ItemTags.SHOVELS, ItemTags.HOES, ItemTags.SPEARS);

    private static final Map<Player, EnumMap<InteractionHand, Item>> itemsCache = new WeakHashMap<>();
    private static final Map<Player, Object2IntMap<Item>> usedCache = new WeakHashMap<>();

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !InvTweaksConfig.getPlayerAutoRefill(player)) {
            return;
        }
        EnumMap<InteractionHand, Item> cached = itemsCache.computeIfAbsent(player, k -> new EnumMap<>(InteractionHand.class));
        Object2IntMap<Item> ucached = usedCache.computeIfAbsent(player, k -> new Object2IntOpenHashMap<>());
        for (InteractionHand hand : InteractionHand.values()) {
            Item last = cached.get(hand);
            if (last != null && player.getItemInHand(hand).isEmpty() && player.getStats().getValue(Stats.ITEM_USED.get(last)) > ucached.getOrDefault(last, Integer.MAX_VALUE)) {
                searchForSubstitute(player, hand, last);
            }
            ItemStack held = player.getItemInHand(hand);
            cached.put(hand, held.isEmpty() ? null : held.getItem());
            if (!held.isEmpty()) {
                ucached.put(held.getItem(), player.getStats().getValue(Stats.ITEM_USED.get(held.getItem())));
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        InvTweaksConfig.clearPlayer(event.getEntity());
    }

    private static void searchForSubstitute(Player ent, InteractionHand hand, Item item) {
        ItemStack used = new ItemStack(item);
        if (InvTweaksConfig.isAutoRefillExcluded(ent, used)) {
            return;
        }

        IntList frozen = InvTweaksConfig.getPlayerRules(ent).sortedSlots("/FROZEN");
        Inventory inv = ent.getInventory();
        if (Sorting.isLocked(frozen, inv.getSelectedSlot())) {
            return;
        }

        TagKey<Item> altTag = TOOL_TAGS.stream().filter(used::is).findFirst().orElse(null);

        int alternativeSlot = -1;
        for (int i = 0; i <= Inventory.SLOT_OFFHAND; ++i) {
            if (Sorting.isLocked(frozen, i) || (i >= Inventory.INVENTORY_SIZE && i < Inventory.SLOT_OFFHAND)) {
                continue;
            }
            ItemStack candidate = inv.getItem(i);
            if (candidate.is(item)) {
                ent.setItemInHand(hand, inv.removeItemNoUpdate(i));
                return;
            }
            if (altTag != null && candidate.is(altTag)) {
                alternativeSlot = i;
            }
        }
        if (alternativeSlot >= 0 && ent.getItemInHand(hand).isEmpty()) {
            ent.setItemInHand(hand, inv.removeItemNoUpdate(alternativeSlot));
        }
    }
}
