package invtweaks.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

import java.lang.ref.WeakReference;

/**
 * Shift-clicks every stack that the pointer moves over while shift is held.
 */
public class ShiftHover {
    private static final double SAMPLE_DISTANCE = 4;

    private static WeakReference<Screen> lastScreen = new WeakReference<>(null);
    private static @Nullable Slot lastSlot;
    private static double lastX;
    private static double lastY;
    // Shift may still be held from sneaking when a screen opens, so it has to be pressed again
    private static boolean ready;
    private static boolean moved;
    private static boolean mouseDown;

    private ShiftHover() {
    }

    public static void setMouseDown(boolean down) {
        mouseDown = down;
    }

    public static void update(AbstractContainerScreen<?> screen, Player player, boolean suspended) {
        Minecraft minecraft = Minecraft.getInstance();
        double x = minecraft.mouseHandler.getScaledXPos(minecraft.getWindow());
        double y = minecraft.mouseHandler.getScaledYPos(minecraft.getWindow());
        Slot hovered = ScreenAccess.hoveredSlot(screen);

        if (screen != lastScreen.get()) {
            lastScreen = new WeakReference<>(screen);
            ready = false;
            mouseDown = false;
        }
        boolean shift = minecraft.hasShiftDown();
        if (!shift) {
            ready = true;
        }
        if (!shift || !ready || suspended || mouseDown || !player.containerMenu.getCarried().isEmpty()) {
            moved = false;
            lastSlot = mouseDown ? hovered : null;
        } else if (x != lastX || y != lastY) {
            if (moved && lastSlot != null && hovered != null) {
                visitBetween(screen, player, x, y);
            }
            moved = true;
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
