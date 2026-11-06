package invtweaks.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import java.util.List;

public class ThrowAll {
    private ThrowAll() {
    }

    public static boolean isHandledElsewhere() {
        return ModList.get().isLoaded("inventoryessentials");
    }

    public static boolean execute(Player player, Slot hovered, String screenClass) {
        MultiPlayerGameMode gameMode = Minecraft.getInstance().gameMode;
        if (gameMode == null || !hovered.hasItem() || !player.containerMenu.getCarried().isEmpty()) {
            return false;
        }
        ItemStack type = hovered.getItem().copy();
        List<Slot> side = Utils.isPlayerSlot(hovered) ? QuickStack.playerSlots(player) : Sorting.externalSlots(player, screenClass);
        int containerId = player.containerMenu.containerId;
        gameMode.handleInventoryMouseClick(containerId, hovered.index, 1, ClickType.THROW, player);
        for (Slot slot : side) {
            if (slot != hovered && slot.hasItem() && slot.mayPickup(player) && Utils.STACKABLE.equivalent(slot.getItem(), type)) {
                gameMode.handleInventoryMouseClick(containerId, slot.index, 1, ClickType.THROW, player);
            }
        }
        return true;
    }
}
