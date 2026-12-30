package invtweaks.events;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ServerboundPlayChannelEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import invtweaks.util.ScreenAccess;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.resources.Identifier;
import invtweaks.InvTweaksMod;
import invtweaks.config.ContOverride;
import invtweaks.config.InvTweaksConfig;
import invtweaks.gui.InvTweaksButtonLayout;
import invtweaks.gui.InvTweaksButtonQuickStack;
import invtweaks.gui.InvTweaksButtonSort;
import invtweaks.network.PacketQuickStack;
import invtweaks.network.PacketSortInv;
import invtweaks.network.PacketSortLayout;
import invtweaks.network.PacketSortOrdered;
import invtweaks.util.ClientSortOrder;
import invtweaks.util.ClientUtils;
import invtweaks.util.QuickStack;
import invtweaks.util.ShiftHover;
import invtweaks.util.SortLayout;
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
import net.minecraft.util.Util;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;
import java.lang.ref.WeakReference;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

public class ClientEvents {
    public static final int MIN_SLOTS = 9;
    private static final int CONFIG_CHECK_TICKS = 40;
    private static int ticks;
    private static final int BUTTON_OFFSET = 17;
    private static final int BUTTON_SPACING = 18;

    private static final Set<Screen> screensWithExtSort = Collections.newSetFromMap(new WeakHashMap<>());
    private static final long LAYOUT_CYCLE_MILLIS = 2000;
    private static final int LAYOUT_BUTTON_MIN_COLUMNS = 9;
    private static final int LAYOUT_BUTTON_MIN_TITLE_HEIGHT = 17;

    private static WeakReference<Screen> lastSortedScreen = new WeakReference<>(null);
    private static SortLayout lastLayout = SortLayout.DEFAULT;
    private static long lastSortMillis;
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
            ClientPlayNetworking.send(new PacketSortOrdered(isPlayer, screenClass, ClientSortOrder.ranks(player, isPlayer)));
        } else if (ClientUtils.serverConnectionExists()) {
            ClientPlayNetworking.send(new PacketSortInv(isPlayer, screenClass));
        } else {
            Sorting.executeSort(player, isPlayer, screenClass, ClientSortOrder.comparator());
        }
    }

    private static void requestLayoutSort(SortLayout layout, String screenClass) {
        Player player = ClientUtils.safeGetPlayer();
        if (player == null) {
            return;
        }
        if (layout == SortLayout.DEFAULT) {
            requestSort(false, screenClass);
        } else if (ClientUtils.serverHasChannel(PacketSortLayout.TYPE)) {
            ClientPlayNetworking.send(new PacketSortLayout(layout == SortLayout.COLUMNS, screenClass, ClientSortOrder.ranks(player, false)));
        } else {
            Sorting.executeSort(player, false, screenClass, ClientSortOrder.comparator(), layout);
        }
    }

    // Sorting the same container again shortly afterwards moves on to the next layout
    private static SortLayout nextLayout(Screen screen, String screenClass) {
        Player player = ClientUtils.safeGetPlayer();
        long now = Util.getMillis();
        boolean cycle = screen == lastSortedScreen.get() && now - lastSortMillis <= LAYOUT_CYCLE_MILLIS
                && player != null && Sorting.SlotGrid.of(Sorting.externalSlots(player, screenClass)) != null;
        lastLayout = cycle ? lastLayout.next() : SortLayout.DEFAULT;
        lastSortedScreen = new WeakReference<>(screen);
        lastSortMillis = now;
        return lastLayout;
    }

    private static void requestSortFromInput(boolean isPlayer, String screenClass) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
        Screen screen = Minecraft.getInstance().gui.screen();
        if (isPlayer || screen == null) {
            requestSort(isPlayer, screenClass);
        } else {
            requestLayoutSort(nextLayout(screen, screenClass), screenClass);
        }
    }

    private static void requestQuickStack(boolean fromPlayer, String screenClass) {
        Player player = ClientUtils.safeGetPlayer();
        if (player == null) {
            return;
        }
        boolean moveAll = ClientUtils.isQuickStackAllDown();
        if (ClientUtils.serverHasChannel(PacketQuickStack.TYPE)) {
            ClientPlayNetworking.send(new PacketQuickStack(fromPlayer, moveAll, screenClass));
        } else {
            QuickStack.execute(player, fromPlayer, moveAll, screenClass);
        }
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ClientEvents::onClientTick);
        ClientPlayConnectionEvents.JOIN.register((listener, sender, client) -> client.execute(() -> InvTweaksConfig.setDirty(true)));
        // The server can list its channels after the join, and only then can it be sent the config
        ServerboundPlayChannelEvents.REGISTER.register((listener, sender, client, channels) -> client.execute(() -> InvTweaksConfig.setDirty(true)));
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> onScreenInit(screen));
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Identifier.fromNamespaceAndPath(InvTweaksMod.MODID, "quick_view"), ClientEvents::renderOverlay);
    }

    private static void onClientTick(Minecraft minecraft) {
        if (++ticks % CONFIG_CHECK_TICKS == 0 && InvTweaksConfig.CLIENT_CONFIG.reloadIfChanged()) {
            InvTweaksConfig.setDirty(true);
        }
        if (minecraft.player != null && InvTweaksConfig.isDirty()) {
            if (ClientUtils.serverConnectionExists()) {
                ClientPlayNetworking.send(InvTweaksConfig.getSyncPacket());
            }
            InvTweaksConfig.setDirty(false);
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

    private static void onScreenInit(Screen opened) {
        if (!(opened instanceof AbstractContainerScreen<?> screen) || screen instanceof CreativeModeInventoryScreen) {
            return;
        }
        ScreenEvents.beforeExtract(screen).register((s, graphics) -> onScreenRender(screen));
        ScreenKeyboardEvents.allowKeyPress(screen).register((s, key) -> !onKeyPressed(screen, key));
        ScreenMouseEvents.allowMouseClick(screen).register((s, click) -> {
            ShiftHover.setMouseDown(true);
            return !onMouseButtonPressed(screen, click);
        });
        ScreenMouseEvents.allowMouseRelease(screen).register((s, click) -> {
            ShiftHover.setMouseDown(false);
            return true;
        });
        String screenClass = screen.getClass().getName();
        if (InvTweaksConfig.isDebugEnabled()) {
            InvTweaksMod.LOGGER.info("Opened screen {} with menu {}", screenClass, screen.getMenu().getClass().getName());
        }

        Slot playerPlacement = getDefaultButtonPlacement(screen.getMenu().slots, Utils::isPlayerSlot);
        boolean hasPlayerSortButton = playerPlacement != null && InvTweaksConfig.isSortEnabled(true) && InvTweaksConfig.isButtonEnabled(true);
        if (hasPlayerSortButton) {
            Screens.getWidgets(screen).add(new InvTweaksButtonSort(
                    screen, playerPlacement.x + BUTTON_OFFSET,
                    playerPlacement.y,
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
                Screens.getWidgets(screen).add(new InvTweaksButtonSort(screen, x, y, btn -> requestSort(false, screenClass)));
                hasExtSortButton = true;
            }
            if (player != null && InvTweaksConfig.isButtonEnabled(false)) {
                addLayoutButtons(screen, screenClass, Sorting.SlotGrid.of(Sorting.externalSlots(player, screenClass)));
            }
        }

        if (hasButtonPosition && InvTweaksConfig.isQuickStackEnabled()) {
            Screens.getWidgets(screen).add(new InvTweaksButtonQuickStack(
                    screen, x,
                    y + (hasExtSortButton ? BUTTON_SPACING : 0),
                    false,
                    btn -> requestQuickStack(false, screenClass)));
            if (playerPlacement != null) {
                Screens.getWidgets(screen).add(new InvTweaksButtonQuickStack(
                        screen, playerPlacement.x + BUTTON_OFFSET,
                        playerPlacement.y + (hasPlayerSortButton ? BUTTON_SPACING : 0),
                        true,
                        btn -> requestQuickStack(true, screenClass)));
            }
        }
    }

    private static void addLayoutButtons(AbstractContainerScreen<?> screen, String screenClass, Sorting.@Nullable SlotGrid grid) {
        if (grid == null || grid.cols() < LAYOUT_BUTTON_MIN_COLUMNS || grid.slots().getFirst().y < LAYOUT_BUTTON_MIN_TITLE_HEIGHT) {
            return;
        }
        Slot topRight = grid.slots().get(grid.cols() - 1);
        int x = topRight.x + 16 - InvTweaksButtonLayout.SIZE;
        int y = topRight.y - InvTweaksButtonLayout.SIZE - 2;
        Screens.getWidgets(screen).add(new InvTweaksButtonLayout(screen, x - InvTweaksButtonLayout.SIZE - 2, y, SortLayout.COLUMNS,
                btn -> requestLayoutSort(SortLayout.COLUMNS, screenClass)));
        Screens.getWidgets(screen).add(new InvTweaksButtonLayout(screen, x, y, SortLayout.ROWS,
                btn -> requestLayoutSort(SortLayout.ROWS, screenClass)));
    }

    private static void onScreenRender(AbstractContainerScreen<?> screen) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !InvTweaksConfig.isShiftHoverEnabled()) {
            return;
        }
        boolean suspended = player.isSpectator() || screen.getFocused() instanceof EditBox || isJEIKeyboardActive.getAsBoolean();
        ShiftHover.update(screen, player, suspended);
    }

    /** @return whether the key press was used up */
    private static boolean onKeyPressed(AbstractContainerScreen<?> screen, KeyEvent keyEvent) {
        if (screen.getFocused() instanceof EditBox || isJEIKeyboardActive.getAsBoolean()) {
            return false;
        }
        String screenClass = screen.getClass().getName();
        Slot hovered = ScreenAccess.hoveredSlot(screen);

        if (InvTweaksConfig.isThrowAllEnabled()
                && !ThrowAll.isHandledElsewhere()
                && keyEvent.hasControlDown() && keyEvent.hasShiftDown()
                && Minecraft.getInstance().options.keyDrop.matches(keyEvent)) {
            Player player = Minecraft.getInstance().player;
            if (hovered != null && player != null && ThrowAll.execute(player, hovered, screenClass)) {
                return true;
            }
        }
        if (InvTweaksConfig.isSortEnabled(true) && KeyMappingHelper.isActiveAndMatches(KeyMappings.SORT_PLAYER, keyEvent)) {
            requestSortFromInput(true, screenClass);
        }
        if (InvTweaksConfig.isSortEnabled(false) && screensWithExtSort.contains(screen) && KeyMappingHelper.isActiveAndMatches(KeyMappings.SORT_INVENTORY, keyEvent)) {
            requestSortFromInput(false, screenClass);
        }
        if (hovered != null && KeyMappingHelper.isActiveAndMatches(KeyMappings.SORT_EITHER, keyEvent)) {
            boolean isPlayerSort = Utils.isPlayerSlot(hovered);
            if (InvTweaksConfig.isSortEnabled(isPlayerSort) && (isPlayerSort || screensWithExtSort.contains(screen))) {
                requestSortFromInput(isPlayerSort, screenClass);
            }
        }
        return false;
    }

    /** @return whether the click was used up */
    private static boolean onMouseButtonPressed(AbstractContainerScreen<?> screen, MouseButtonEvent click) {
        if (!KeyMappingHelper.isActiveAndMatches(KeyMappings.SORT_EITHER, click)) {
            return false;
        }
        Slot slot = ScreenAccess.hoveredSlot(screen);
        if (slot == null) {
            return false;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && player.hasInfiniteMaterials() && slot.hasItem()) {
            return false;
        }
        boolean isPlayerSort = Utils.isPlayerSlot(slot);
        if (InvTweaksConfig.isSortEnabled(isPlayerSort) && (isPlayerSort || screensWithExtSort.contains(screen))) {
            requestSortFromInput(isPlayerSort, screen.getClass().getName());
            return true;
        }
        return false;
    }

    private static void renderOverlay(GuiGraphicsExtractor graphics) {
        if (!InvTweaksConfig.isQuickViewEnabled()) {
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
        graphics.item(player, toRender, x, y, 0);
        graphics.itemDecorations(minecraft.font, toRender, x, y);
    }
}
