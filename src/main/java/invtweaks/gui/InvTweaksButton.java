package invtweaks.gui;

import invtweaks.InvTweaksMod;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.gui.widget.ExtendedButton;


public class InvTweaksButton extends ExtendedButton {
    protected static final Identifier button =
            Identifier.fromNamespaceAndPath(InvTweaksMod.MODID, "textures/gui/button_sprites.png");
    private final int tx;
    private final int ty;

    public InvTweaksButton(int x, int y, int tx, int ty, OnPress handler) {
        super(x, y, 14, 16, Component.empty(), handler);
        this.tx = tx;
        this.ty = ty;
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, button, getX(), getY(), textureX(), ty + (isHovered() ? 16 : 0), 14, 16, 256, 256);
    }

    protected int textureX() {
        return tx;
    }
}
