package invtweaks.gui;

import invtweaks.util.ScreenAccess;
import net.minecraft.client.gui.components.Button;
import invtweaks.InvTweaksMod;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;


public class InvTweaksButton extends Button {
    protected static final Identifier button =
            Identifier.fromNamespaceAndPath(InvTweaksMod.MODID, "textures/gui/button_sprites.png");
    private final AbstractContainerScreen<?> screen;
    private final int initialLeft;
    private final int initialTop;
    private final int tx;
    private final int ty;

    /**
     * @param x x-position relative to the left edge of the screen's GUI
     * @param y y-position relative to the top edge of the screen's GUI
     */
    public InvTweaksButton(AbstractContainerScreen<?> screen, int x, int y, int tx, int ty, OnPress handler) {
        this.screen = screen;
        this.initialLeft = ScreenAccess.left(screen);
        this.initialTop = ScreenAccess.top(screen);
        super(ScreenAccess.left(screen) + x, ScreenAccess.top(screen) + y, 14, 16, Component.empty(), handler, DEFAULT_NARRATION);
        this.tx = tx;
        this.ty = ty;
    }

    // The GUI can move without the screen being initialized again, e.g. when the recipe book is toggled
    @Override
    public int getX() {
        return super.getX() + ScreenAccess.left(screen) - initialLeft;
    }

    @Override
    public int getY() {
        return super.getY() + ScreenAccess.top(screen) - initialTop;
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics) {
        graphics.blit(GuiPipeline.TEXTURED, button, getX(), getY(), textureX(), ty + (isHovered() ? 16 : 0), 14, 16, 256, 256);
    }

    protected int textureX() {
        return tx;
    }
}
