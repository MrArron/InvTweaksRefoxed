package invtweaks.util;

import invtweaks.mixin.ContainerScreenAccessor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

/** The parts of a container screen that Minecraft keeps to itself. */
public class ScreenAccess {
    private ScreenAccess() {
    }

    public static int left(AbstractContainerScreen<?> screen) {
        return ((ContainerScreenAccessor) screen).invtweaks$leftPos();
    }

    public static int top(AbstractContainerScreen<?> screen) {
        return ((ContainerScreenAccessor) screen).invtweaks$topPos();
    }

    public static void forgetDoubleClick(AbstractContainerScreen<?> screen) {
        ((ContainerScreenAccessor) screen).invtweaks$setDoubleclick(false);
    }

    public static @Nullable Slot hoveredSlot(AbstractContainerScreen<?> screen) {
        SlotWidget widget = ((ContainerScreenAccessor) screen).invtweaks$hoveredSlot();
        return widget == null ? null : widget.slot();
    }
}
