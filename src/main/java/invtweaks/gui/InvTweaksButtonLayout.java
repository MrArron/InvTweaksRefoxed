package invtweaks.gui;

import invtweaks.util.SortLayout;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;

/**
 * A small button for the title bar of a container that sorts it in columns or rows.
 */
public class InvTweaksButtonLayout extends InvTweaksButton {
    public static final int SIZE = 11;
    private static final int BACKGROUND = 0xFF373737;
    private static final int COLOR = 0xFFFFFFFF;
    private static final int HOVERED_COLOR = 0xFF00FFA0;

    private final SortLayout layout;

    public InvTweaksButtonLayout(AbstractContainerScreen<?> screen, int x, int y, SortLayout layout, OnPress handler) {
        super(screen, x, y, 0, 0, handler);
        this.layout = layout;
        setSize(SIZE, SIZE);
        setTooltip(Tooltip.create(Component.translatable(layout == SortLayout.COLUMNS ? "invtweaks.button.sort.columns" : "invtweaks.button.sort.rows")));
    }

    public SortLayout getLayout() {
        return layout;
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics) {
        int x = getX();
        int y = getY();
        int color = isHovered() ? HOVERED_COLOR : COLOR;
        graphics.fill(x, y, x + SIZE, y + SIZE, BACKGROUND);
        for (int offset = 2; offset < SIZE - 2; offset += 3) {
            if (layout == SortLayout.COLUMNS) {
                graphics.fill(x + offset, y + 2, x + offset + 1, y + SIZE - 2, color);
            } else {
                graphics.fill(x + 2, y + offset, x + SIZE - 2, y + offset + 1, color);
            }
        }
    }
}
