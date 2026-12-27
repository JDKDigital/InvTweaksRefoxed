package invtweaks.gui;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

public class InvTweaksButtonSort extends InvTweaksButton {

    public InvTweaksButtonSort(AbstractContainerScreen<?> screen, int x, int y, OnPress handler) {
        super(screen, x, y, 0, 0, handler);
    }
}
