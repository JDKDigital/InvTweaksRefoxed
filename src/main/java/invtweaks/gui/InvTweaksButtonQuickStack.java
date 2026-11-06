package invtweaks.gui;

import invtweaks.util.ClientUtils;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

public class InvTweaksButtonQuickStack extends InvTweaksButton {
    private final boolean towardsContainer;

    public InvTweaksButtonQuickStack(int x, int y, boolean towardsContainer, OnPress handler) {
        super(x, y, towardsContainer ? 14 : 28, 0, handler);
        this.towardsContainer = towardsContainer;
        setTooltip(Tooltip.create(Component.translatable(towardsContainer ? "invtweaks.button.quick_stack.to_container" : "invtweaks.button.quick_stack.to_player")));
    }

    public boolean isTowardsContainer() {
        return towardsContainer;
    }

    @Override
    protected int textureX() {
        return (towardsContainer ? 14 : 28) + (ClientUtils.isQuickStackAllDown() ? 28 : 0);
    }
}
