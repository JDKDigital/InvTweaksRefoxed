package invtweaks.events;

import com.mojang.blaze3d.platform.InputConstants;
import invtweaks.InvTweaksMod;
import invtweaks.config.ContOverride;
import invtweaks.config.InvTweaksConfig;
import invtweaks.gui.InvTweaksButtonQuickStack;
import invtweaks.gui.InvTweaksButtonSort;
import invtweaks.network.PacketQuickStack;
import invtweaks.network.PacketSortInv;
import invtweaks.network.PacketSortOrdered;
import invtweaks.util.ClientSortOrder;
import invtweaks.util.ClientUtils;
import invtweaks.util.QuickStack;
import invtweaks.util.Sorting;
import invtweaks.util.ThrowAll;
import invtweaks.util.Utils;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.client.event.RenderHudLayerEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.VanillaHudLayers;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import org.jspecify.annotations.Nullable;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

@EventBusSubscriber(modid = InvTweaksMod.MODID, value = Dist.CLIENT)
public class ClientEvents {
    public static final int MIN_SLOTS = 9;
    private static final int BUTTON_OFFSET = 17;
    private static final int BUTTON_SPACING = 18;

    private static final Set<Screen> screensWithExtSort = Collections.newSetFromMap(new WeakHashMap<>());
    private static BooleanSupplier isJEIKeyboardActive = () -> false;

    private ClientEvents() {
    }

    public static void setJEIKeyboardActiveFn(BooleanSupplier query) {
        isJEIKeyboardActive = query;
    }

    private static void requestSort(boolean isPlayer, String screenClass) {
        Player player = ClientUtils.safeGetPlayer();
        if (player == null) {
            return;
        }
        if (ClientUtils.serverHasChannel(PacketSortOrdered.TYPE)) {
            ClientPacketDistributor.sendToServer(new PacketSortOrdered(isPlayer, screenClass, ClientSortOrder.ranks(player, isPlayer)));
        } else if (ClientUtils.serverConnectionExists()) {
            ClientPacketDistributor.sendToServer(new PacketSortInv(isPlayer, screenClass));
        } else {
            Sorting.executeSort(player, isPlayer, screenClass, ClientSortOrder.comparator());
        }
    }

    private static void requestSortFromInput(boolean isPlayer, String screenClass) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
        requestSort(isPlayer, screenClass);
    }

    private static void requestQuickStack(boolean fromPlayer, String screenClass) {
        Player player = ClientUtils.safeGetPlayer();
        if (player == null) {
            return;
        }
        boolean moveAll = ClientUtils.isQuickStackAllDown();
        if (ClientUtils.serverHasChannel(PacketQuickStack.TYPE)) {
            ClientPacketDistributor.sendToServer(new PacketQuickStack(fromPlayer, moveAll, screenClass));
        } else {
            QuickStack.execute(player, fromPlayer, moveAll, screenClass);
        }
    }

    @SubscribeEvent
    public static void onConfigLoad(ModConfigEvent.Loading event) {
        markConfigDirty();
    }

    @SubscribeEvent
    public static void onConfigReload(ModConfigEvent.Reloading event) {
        markConfigDirty();
    }

    private static void markConfigDirty() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) {
            InvTweaksConfig.setDirty(true);
        } else {
            minecraft.execute(() -> InvTweaksConfig.setDirty(true));
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity().level().isClientSide() && InvTweaksConfig.isDirty()) {
            if (ClientUtils.serverConnectionExists()) {
                ClientPacketDistributor.sendToServer(InvTweaksConfig.getSyncPacket());
            }
            InvTweaksConfig.setDirty(false);
        }
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() == ClientUtils.safeGetPlayer()) {
            InvTweaksConfig.setDirty(true);
        }
    }

    public static @Nullable Slot getDefaultButtonPlacement(Collection<Slot> slots, Predicate<Slot> filter) {
        List<Slot> candidates = slots.stream().filter(filter).toList();
        if (candidates.size() < MIN_SLOTS) {
            return null;
        }
        return candidates.stream()
                .max(Comparator.<Slot>comparingInt(slot -> slot.x).thenComparingInt(slot -> -slot.y))
                .orElse(null);
    }

    @SubscribeEvent
    public static void onScreenEventInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen) || screen instanceof CreativeModeInventoryScreen) {
            return;
        }
        String screenClass = screen.getClass().getName();
        if (InvTweaksConfig.isDebugEnabled()) {
            InvTweaksMod.LOGGER.info("Opened screen {} with menu {}", screenClass, screen.getMenu().getClass().getName());
        }

        Slot playerPlacement = getDefaultButtonPlacement(screen.getMenu().slots, Utils::isPlayerSlot);
        boolean hasPlayerSortButton = playerPlacement != null && InvTweaksConfig.isSortEnabled(true) && InvTweaksConfig.isButtonEnabled(true);
        if (hasPlayerSortButton) {
            event.addListener(new InvTweaksButtonSort(
                    screen.getLeftPos() + playerPlacement.x + BUTTON_OFFSET,
                    screen.getTopPos() + playerPlacement.y,
                    btn -> requestSort(true, screenClass)));
        }

        Player player = Minecraft.getInstance().player;
        ContOverride override = player == null ? null : InvTweaksConfig.getPlayerContOverride(player, screenClass, screen.getMenu().getClass().getName());
        if (screen instanceof InventoryScreen || (override != null && override.isSortDisabled())) {
            return;
        }

        int x = override != null ? override.getX() : InvTweaksConfig.NO_POS_OVERRIDE;
        int y = override != null ? override.getY() : InvTweaksConfig.NO_POS_OVERRIDE;
        Slot placement = getDefaultButtonPlacement(screen.getMenu().slots,
                slot -> slot.isActive() && !(Utils.isPlayerSlot(slot) || slot.container instanceof CraftingContainer));
        if (placement != null) {
            if (x == InvTweaksConfig.NO_POS_OVERRIDE) {
                x = placement.x + BUTTON_OFFSET;
            }
            if (y == InvTweaksConfig.NO_POS_OVERRIDE) {
                y = placement.y;
            }
        }

        boolean hasButtonPosition = x != InvTweaksConfig.NO_POS_OVERRIDE && y != InvTweaksConfig.NO_POS_OVERRIDE;
        boolean hasExtSortButton = false;
        if (InvTweaksConfig.isSortEnabled(false)) {
            screensWithExtSort.add(screen);
            if (hasButtonPosition && InvTweaksConfig.isButtonEnabled(false)) {
                event.addListener(new InvTweaksButtonSort(screen.getLeftPos() + x, screen.getTopPos() + y, btn -> requestSort(false, screenClass)));
                hasExtSortButton = true;
            }
        }

        if (hasButtonPosition && InvTweaksConfig.isQuickStackEnabled()) {
            event.addListener(new InvTweaksButtonQuickStack(
                    screen.getLeftPos() + x,
                    screen.getTopPos() + y + (hasExtSortButton ? BUTTON_SPACING : 0),
                    false,
                    btn -> requestQuickStack(false, screenClass)));
            if (playerPlacement != null) {
                event.addListener(new InvTweaksButtonQuickStack(
                        screen.getLeftPos() + playerPlacement.x + BUTTON_OFFSET,
                        screen.getTopPos() + playerPlacement.y + (hasPlayerSortButton ? BUTTON_SPACING : 0),
                        true,
                        btn -> requestQuickStack(true, screenClass)));
            }
        }
    }

    @SubscribeEvent
    public static void onKeyPressed(ScreenEvent.KeyPressed.Pre event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen)
                || screen instanceof CreativeModeInventoryScreen
                || screen.getFocused() instanceof EditBox
                || isJEIKeyboardActive.getAsBoolean()) {
            return;
        }
        String screenClass = screen.getClass().getName();
        KeyEvent keyEvent = event.getKeyEvent();
        InputConstants.Key key = InputConstants.getKey(keyEvent);
        Slot hovered = screen.getRawHoveredSlot();

        if (InvTweaksConfig.isThrowAllEnabled()
                && !ThrowAll.isHandledElsewhere()
                && keyEvent.hasControlDown() && keyEvent.hasShiftDown()
                && Minecraft.getInstance().options.keyDrop.matches(keyEvent)) {
            Player player = Minecraft.getInstance().player;
            if (hovered != null && player != null && ThrowAll.execute(player, hovered, screenClass)) {
                event.setCanceled(true);
                return;
            }
        }
        if (InvTweaksConfig.isSortEnabled(true) && KeyMappings.SORT_PLAYER.isActiveAndMatches(key)) {
            requestSortFromInput(true, screenClass);
        }
        if (InvTweaksConfig.isSortEnabled(false) && screensWithExtSort.contains(screen) && KeyMappings.SORT_INVENTORY.isActiveAndMatches(key)) {
            requestSortFromInput(false, screenClass);
        }
        if (hovered != null && KeyMappings.SORT_EITHER.isActiveAndMatches(key)) {
            boolean isPlayerSort = Utils.isPlayerSlot(hovered);
            if (InvTweaksConfig.isSortEnabled(isPlayerSort) && (isPlayerSort || screensWithExtSort.contains(screen))) {
                requestSortFromInput(isPlayerSort, screenClass);
            }
        }
    }

    @SubscribeEvent
    public static void onMouseButtonPressed(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen) || screen instanceof CreativeModeInventoryScreen) {
            return;
        }
        if (!KeyMappings.SORT_EITHER.getKeyConflictContext().isActive() || !KeyMappings.SORT_EITHER.matchesMouse(event.getMouseButtonEvent())) {
            return;
        }
        Slot slot = screen.getRawHoveredSlot();
        if (slot == null) {
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && player.hasInfiniteMaterials() && slot.hasItem()) {
            return;
        }
        boolean isPlayerSort = Utils.isPlayerSlot(slot);
        if (InvTweaksConfig.isSortEnabled(isPlayerSort) && (isPlayerSort || screensWithExtSort.contains(screen))) {
            requestSortFromInput(isPlayerSort, screen.getClass().getName());
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void renderOverlay(RenderHudLayerEvent.Post event) {
        if (!event.getName().equals(VanillaHudLayers.HOTBAR) || !InvTweaksConfig.isQuickViewEnabled()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) {
            return;
        }
        IntList frozen = InvTweaksConfig.getPlayerRules(player).sortedSlots("/FROZEN");
        if (Sorting.isLocked(frozen, player.getInventory().getSelectedSlot())) {
            return;
        }

        ItemStack held = player.getMainHandItem();
        List<ItemStack> items = player.getInventory().getNonEquipmentItems();
        int itemCount = 0;
        for (int i = 0; i < items.size(); i++) {
            if (!Sorting.isLocked(frozen, i) && ItemStack.isSameItemSameComponents(items.get(i), held)) {
                itemCount += items.get(i).getCount();
            }
        }
        if (itemCount <= held.getCount()) {
            return;
        }

        int centerX = minecraft.getWindow().getGuiScaledWidth() / 2;
        int y = minecraft.getWindow().getGuiScaledHeight() - 16 - 3;
        int x = player.getMainArm() == HumanoidArm.RIGHT ? centerX + 91 + 10 : centerX - 91 - 26;
        ItemStack toRender = held.copyWithCount(itemCount);
        event.getGuiGraphics().item(player, toRender, x, y, 0);
        event.getGuiGraphics().itemDecorations(minecraft.font, toRender, x, y);
    }
}
