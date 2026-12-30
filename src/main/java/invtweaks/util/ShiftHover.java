package invtweaks.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

import java.lang.ref.WeakReference;

/**
 * Shift-clicks every stack that the pointer is dragged over while shift and the left mouse button are held.
 */
public class ShiftHover {
    private static final double SAMPLE_DISTANCE = 4;

    private static WeakReference<Screen> lastScreen = new WeakReference<>(null);
    private static @Nullable Slot lastSlot;
    private static double lastX;
    private static double lastY;
    private static boolean dragging;

    private ShiftHover() {
    }

    /** Minecraft handles the slot under the pointer itself, as a normal click, so the drag starts from there. */
    public static void press(AbstractContainerScreen<?> screen, MouseButtonEvent click) {
        boolean onButton = screen.children().stream().anyMatch(child -> child instanceof AbstractButton && child.isMouseOver(click.x(), click.y()));
        dragging = click.isLeftMouse() && !onButton;
        lastScreen = new WeakReference<>(screen);
        lastSlot = ScreenAccess.hoveredSlot(screen);
        lastX = click.x();
        lastY = click.y();
    }

    public static void release() {
        dragging = false;
    }

    public static void update(AbstractContainerScreen<?> screen, Player player, boolean suspended) {
        Minecraft minecraft = Minecraft.getInstance();
        double x = minecraft.mouseHandler.getScaledXPos(minecraft.getWindow());
        double y = minecraft.mouseHandler.getScaledYPos(minecraft.getWindow());
        Slot hovered = ScreenAccess.hoveredSlot(screen);

        if (screen != lastScreen.get()) {
            lastScreen = new WeakReference<>(screen);
            dragging = false;
        }
        if (!dragging || suspended || !minecraft.hasShiftDown() || !player.containerMenu.getCarried().isEmpty()) {
            lastSlot = hovered;
        } else if (x != lastX || y != lastY) {
            if (lastSlot != null && hovered != null) {
                visitBetween(screen, player, x, y);
            }
            if (hovered != null && hovered != lastSlot) {
                // Otherwise letting go after a double-click also moves every stack of the last item
                ScreenAccess.forgetDoubleClick(screen);
            }
            visit(player, hovered);
        }
        lastX = x;
        lastY = y;
    }

    // A fast pointer can skip slots from one frame to the next
    private static void visitBetween(AbstractContainerScreen<?> screen, Player player, double x, double y) {
        int samples = (int) (Math.hypot(x - lastX, y - lastY) / SAMPLE_DISTANCE);
        for (int i = 1; i <= samples; i++) {
            double progress = (double) i / (samples + 1);
            double slotX = lastX + (x - lastX) * progress - ScreenAccess.left(screen);
            double slotY = lastY + (y - lastY) * progress - ScreenAccess.top(screen);
            for (Slot slot : screen.getMenu().slots) {
                if (slot.isActive() && slotX >= slot.x && slotX < slot.x + 16 && slotY >= slot.y && slotY < slot.y + 16) {
                    visit(player, slot);
                    break;
                }
            }
        }
    }

    private static void visit(Player player, @Nullable Slot slot) {
        if (slot == lastSlot) {
            return;
        }
        lastSlot = slot;
        MultiPlayerGameMode gameMode = Minecraft.getInstance().gameMode;
        // Slots that do not take their own item back are results, and taking those can use up ingredients
        if (gameMode != null && slot != null && slot.hasItem() && slot.mayPickup(player) && slot.mayPlace(slot.getItem())) {
            gameMode.handleContainerInput(player.containerMenu.containerId, slot.index, 0, ContainerInput.QUICK_MOVE, player);
        }
    }
}
