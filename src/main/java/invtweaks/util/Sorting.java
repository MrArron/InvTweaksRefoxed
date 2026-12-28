package invtweaks.util;

import com.google.common.base.Equivalence;
import invtweaks.InvTweaksMod;
import invtweaks.config.Category;
import invtweaks.config.ContOverride;
import invtweaks.config.InvTweaksConfig;
import invtweaks.config.Ruleset;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot;

import org.jspecify.annotations.Nullable;
import java.util.*;
import java.util.function.Function;
import java.util.function.IntPredicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public class Sorting {
    private Sorting() {
    }

    public static void executeSort(Player player, boolean isPlayerSort, String screenClass, Comparator<ItemStack> order) {
        executeSort(player, isPlayerSort, screenClass, order, SortLayout.DEFAULT);
    }

    public static void executeSort(Player player, boolean isPlayerSort, String screenClass, Comparator<ItemStack> order, SortLayout layout) {
        if (InvTweaksConfig.isDebugEnabled()) {
            InvTweaksMod.LOGGER.debug("Sorting {} in screen {}", isPlayerSort ? "player inventory" : "container", screenClass);
        }
        if (isPlayerSort) {
            Map<String, Category> cats = InvTweaksConfig.getPlayerCats(player);
            Ruleset rules = InvTweaksConfig.getPlayerRules(player);
            IntList lockedSlots = lockedPlayerSlots(player, rules);
            if (player instanceof ServerPlayer serverPlayer) {
                playerSortServer(serverPlayer, cats, rules, lockedSlots, order);
            } else {
                playerSortClient(player, cats, rules, lockedSlots, order);
            }
        } else {
            List<Slot> validSlots = externalSlots(player, screenClass);
            if (validSlots.isEmpty()) {
                return;
            }
            if (player instanceof ServerPlayer serverPlayer) {
                inventorySortServer(serverPlayer, validSlots, order, layout);
            } else {
                inventorySortClient(player, validSlots, order, layout);
            }
        }
    }

    public static Comparator<ItemStack> orderFromRanks(Player player, boolean isPlayerSort, List<Integer> ranks) {
        List<ItemStack> stacks = isPlayerSort
                ? player.getInventory().getNonEquipmentItems()
                : player.containerMenu.slots.stream().map(Slot::getItem).toList();
        Map<Equivalence.Wrapper<ItemStack>, Integer> rankOf = new HashMap<>();
        for (int i = 0; i < Math.min(stacks.size(), ranks.size()); i++) {
            ItemStack stack = stacks.get(i);
            int rank = ranks.get(i);
            if (!stack.isEmpty() && rank >= 0) {
                rankOf.merge(Utils.STACKABLE.wrap(stack.copy()), rank, Math::min);
            }
        }
        return Comparator.<ItemStack>comparingInt(stack -> rankOf.getOrDefault(Utils.STACKABLE.wrap(stack), Integer.MAX_VALUE))
                .thenComparing(Utils.FALLBACK_COMPARATOR);
    }

    public static IntList lockedPlayerSlots(Player player, Ruleset rules) {
        IntList lockedSlots = rules.sortedSlots("/LOCKED", "/FROZEN");
        player.containerMenu.slots.stream()
                .filter(slot -> Utils.isPlayerSlot(slot) && slot.hasItem() && !slot.mayPickup(player))
                .mapToInt(Slot::getSlotIndex)
                .forEach(lockedSlots::add);
        lockedSlots.sort(null);
        return lockedSlots;
    }

    public static boolean isLocked(IntList lockedSlots, int index) {
        return Collections.binarySearch(lockedSlots, index) >= 0;
    }

    public static List<Slot> externalSlots(Player player, String screenClass) {
        AbstractContainerMenu cont = player.containerMenu;
        if (cont == player.inventoryMenu) {
            return List.of();
        }
        ContOverride override = InvTweaksConfig.getPlayerContOverride(player, screenClass, cont.getClass().getName());
        if (override != null && override.isSortDisabled()) {
            return List.of();
        }
        IntList sortRange = override != null ? override.getSortRange() : null;
        return (sortRange != null
                ? sortRange.intStream().filter(idx -> 0 <= idx && idx < cont.slots.size()).mapToObj(cont.slots::get)
                : cont.slots.stream())
                .filter(slot -> isSortableContainerSlot(slot) && !Utils.isPlayerSlot(slot))
                .filter(slot -> slot.isActive() && slot.mayPickup(player) && (slot.mayPlace(slot.getItem()) || !slot.hasItem()))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private static boolean isSortableContainerSlot(Slot slot) {
        if (slot instanceof ResourceHandlerSlot) {
            return true;
        }
        return slot.container.getContainerSize() > 0;
    }

    public static void playerSortClient(Player player, Map<String, Category> cats, Ruleset rules, IntList lockedSlots, Comparator<ItemStack> order) {
        Int2ObjectMap<Slot> indexToSlot = player.containerMenu.slots.stream()
                .filter(Utils::isPlayerSlot)
                .filter(slot -> 0 <= slot.getSlotIndex() && slot.getSlotIndex() < Inventory.INVENTORY_SIZE)
                .filter(slot -> !isLocked(lockedSlots, slot.getSlotIndex()))
                .collect(Collectors.toMap(Slot::getSlotIndex, Function.identity(), (u, v) -> u, Int2ObjectOpenHashMap::new));
        sortByClicks(player, List.copyOf(indexToSlot.values()), order, stacks -> {
            Map<Slot, ItemStack> result = new HashMap<>();
            assignPlayerStacks(stacks, cats, rules, indexToSlot::containsKey)
                    .forEach((index, stack) -> result.put(indexToSlot.get(index.intValue()), stack));
            return result;
        });
    }

    private static Map<Integer, ItemStack> assignPlayerStacks(List<ItemStack> sortedStacks, Map<String, Category> cats, Ruleset rules, IntPredicate usable) {
        Map<Integer, ItemStack> result = new HashMap<>();
        LinkedList<ItemStack> stacks = new LinkedList<>(sortedStacks);

        for (Map.Entry<String, Category> ent : cats.entrySet()) {
            Category cat = ent.getValue();
            int[] targets = rules.slots(ent.getKey()).intStream().filter(usable).toArray();
            List<ItemStack> matching = new ArrayList<>();
            Iterator<ItemStack> it = stacks.iterator();
            while (it.hasNext() && matching.size() < targets.length) {
                ItemStack stack = it.next();
                if (cat.checkStack(stack) >= 0) {
                    matching.add(stack);
                    it.remove();
                }
            }
            matching.sort(Comparator.comparingInt(cat::checkStack));
            for (int i = 0; i < matching.size(); i++) {
                result.put(targets[i], matching.get(i));
            }
        }

        for (int idx : rules.fallbackSlots()) {
            if (stacks.isEmpty()) {
                break;
            }
            if (usable.test(idx) && !result.containsKey(idx)) {
                result.put(idx, stacks.removeFirst());
            }
        }
        return result;
    }

    public static void playerSortServer(ServerPlayer player, Map<String, Category> cats, Ruleset rules, IntList lockedSlots, Comparator<ItemStack> order) {
        List<ItemStack> items = player.getInventory().getNonEquipmentItems();
        List<ItemStack> before = items.stream().map(ItemStack::copy).toList();

        List<ItemStack> stacks = Utils.condensed(() -> IntStream.range(0, items.size())
                .filter(idx -> !isLocked(lockedSlots, idx))
                .mapToObj(items::get)
                .filter(stack -> !stack.isEmpty())
                .iterator());
        stacks.sort(order);

        for (int i = 0; i < items.size(); ++i) {
            if (!isLocked(lockedSlots, i)) {
                items.set(i, ItemStack.EMPTY);
            }
        }
        assignPlayerStacks(stacks, cats, rules, idx -> !isLocked(lockedSlots, idx)).forEach(items::set);

        if (!Utils.totals(before).equals(Utils.totals(items))) {
            for (int i = 0; i < before.size(); i++) {
                items.set(i, before.get(i).copy());
            }
            InvTweaksMod.LOGGER.warn("Player sort for {} would have changed item counts, restored the inventory", player.getName().getString());
        }
    }

    public static void inventorySortClient(Player player, List<Slot> validSlots, Comparator<ItemStack> order, SortLayout layout) {
        sortByClicks(player, validSlots, order, stacks -> {
            List<Placement> placements = placements(validSlots, stacks, layout);
            return placements == null ? null : placements.stream().collect(Collectors.toMap(Placement::slot, Placement::stack));
        });
    }

    public static void inventorySortServer(ServerPlayer serverPlayer, List<Slot> validSlots, Comparator<ItemStack> order, SortLayout layout) {
        List<ItemStack> stacks = Utils.condensed(() -> validSlots.stream()
                .map(Slot::getItem)
                .filter(stack -> !stack.isEmpty())
                .iterator());
        stacks.sort(order);

        List<Placement> placements = placements(validSlots, stacks, layout);
        if (placements == null) {
            return;
        }

        List<ItemStack> before = Utils.snapshot(validSlots);
        validSlots.forEach(slot -> slot.set(ItemStack.EMPTY));
        placements.forEach(placement -> placement.slot().set(placement.stack()));
        if (Utils.restoreIfChanged(validSlots, before)) {
            InvTweaksMod.LOGGER.warn("Container sort for {} in {} would have changed item counts, restored the container",
                    serverPlayer.getName().getString(), serverPlayer.containerMenu.getClass().getName());
        }
    }

    private record Placement(Slot slot, ItemStack stack) {
    }

    private static @Nullable List<Placement> placements(List<Slot> validSlots, List<ItemStack> sortedStacks, SortLayout layout) {
        List<Placement> arranged = layout == SortLayout.DEFAULT ? null : layoutPlacements(validSlots, sortedStacks, layout);
        if (arranged != null) {
            return arranged;
        }
        List<Placement> placements = new ArrayList<>();
        Iterator<Slot> slotIt = validSlots.iterator();
        for (ItemStack stack : sortedStacks) {
            ItemStack remaining = stack.copy();
            while (!remaining.isEmpty()) {
                Slot slot = nextAcceptingSlot(slotIt, remaining);
                if (slot == null) {
                    return null;
                }
                placements.add(new Placement(slot, remaining.split(slot.getMaxStackSize(remaining))));
            }
        }
        return placements;
    }

    private static @Nullable List<Placement> layoutPlacements(List<Slot> validSlots, List<ItemStack> sortedStacks, SortLayout layout) {
        SlotGrid grid = SlotGrid.of(validSlots);
        if (grid == null || sortedStacks.size() > validSlots.size()) {
            return null;
        }
        Map<Equivalence.Wrapper<ItemStack>, List<ItemStack>> groups = new LinkedHashMap<>();
        sortedStacks.forEach(stack -> groups.computeIfAbsent(Utils.STACKABLE.wrap(stack), key -> new ArrayList<>()).add(stack));
        List<int[]> arranged = layout.arrange(grid.rows(), grid.cols(), groups.values().stream().mapToInt(List::size).toArray());

        List<Placement> placements = new ArrayList<>();
        Iterator<int[]> targets = arranged.iterator();
        for (List<ItemStack> group : groups.values()) {
            int[] indices = targets.next();
            for (int i = 0; i < indices.length; i++) {
                Slot slot = grid.slots().get(indices[i]);
                ItemStack stack = group.get(i);
                if (!slot.mayPlace(stack) || slot.getMaxStackSize(stack) < stack.getCount()) {
                    return null;
                }
                placements.add(new Placement(slot, stack.copy()));
            }
        }
        return placements;
    }

    /** Container slots that form a full rectangle on the screen, in row-major order. */
    public record SlotGrid(List<Slot> slots, int rows, int cols) {
        public static @Nullable SlotGrid of(List<Slot> slots) {
            int rows = (int) slots.stream().mapToInt(slot -> slot.y).distinct().count();
            int cols = (int) slots.stream().mapToInt(slot -> slot.x).distinct().count();
            long positions = slots.stream().map(slot -> List.of(slot.x, slot.y)).distinct().count();
            if (rows < 2 || cols < 2 || rows * cols != slots.size() || positions != slots.size()) {
                return null;
            }
            List<Slot> ordered = slots.stream()
                    .sorted(Comparator.<Slot>comparingInt(slot -> slot.y).thenComparingInt(slot -> slot.x))
                    .toList();
            return new SlotGrid(ordered, rows, cols);
        }
    }

    private static @Nullable Slot nextAcceptingSlot(Iterator<Slot> slotIt, ItemStack stack) {
        while (slotIt.hasNext()) {
            Slot slot = slotIt.next();
            if (slot.mayPlace(stack) && slot.getMaxStackSize(stack) > 0) {
                return slot;
            }
        }
        return null;
    }

    private static void sortByClicks(Player player, List<Slot> slots, Comparator<ItemStack> order, Function<List<ItemStack>, @Nullable Map<Slot, ItemStack>> planner) {
        MultiPlayerGameMode gameMode = Minecraft.getInstance().gameMode;
        if (gameMode == null || !player.containerMenu.getCarried().isEmpty()) {
            return;
        }
        ClickableSlots clickable = new ClickableSlots(player, gameMode, slots);
        SlotArranger.consolidate(clickable);

        List<ItemStack> stacks = Utils.condensed(() -> slots.stream()
                .map(Slot::getItem)
                .filter(stack -> !stack.isEmpty())
                .iterator());
        stacks.sort(order);
        Map<Slot, ItemStack> plan = planner.apply(stacks);
        if (plan != null) {
            SlotArranger.arrange(clickable, slots.stream()
                    .map(slot -> ClickableSlots.content(plan.getOrDefault(slot, ItemStack.EMPTY)))
                    .collect(Collectors.toCollection(ArrayList::new)));
        }
    }

    private record ClickableSlots(Player player, MultiPlayerGameMode gameMode, List<Slot> slots) implements SlotArranger.Slots {
        static SlotArranger.@Nullable Content content(ItemStack stack) {
            return stack.isEmpty() ? null : new SlotArranger.Content(Utils.STACKABLE.wrap(stack.copy()), stack.getCount());
        }

        @Override
        public int size() {
            return slots.size();
        }

        @Override
        public SlotArranger.@Nullable Content get(int slot) {
            return content(slots.get(slot).getItem());
        }

        @Override
        public int limit(int slot) {
            ItemStack stack = slots.get(slot).getItem();
            return Math.min(slots.get(slot).getMaxStackSize(stack), stack.getMaxStackSize());
        }

        @Override
        public boolean accepts(int slot, int otherSlot) {
            ItemStack stack = slots.get(otherSlot).getItem();
            return slots.get(slot).mayPlace(stack) && slots.get(slot).getMaxStackSize(stack) >= stack.getCount();
        }

        @Override
        public void merge(int from, int to) {
            click(from);
            click(to);
            if (!player.containerMenu.getCarried().isEmpty()) {
                click(from);
            }
        }

        @Override
        public void swap(int first, int second) {
            if (isBundle(first) || isBundle(second)) {
                swapThroughHotbar(first, second);
            } else {
                merge(first, second);
            }
        }

        private boolean isBundle(int slot) {
            return slots.get(slot).getItem().getItem() instanceof BundleItem;
        }

        // Clicking a bundle with another item would put that item into the bundle
        private void swapThroughHotbar(int first, int second) {
            Inventory inventory = player.getInventory();
            for (int hotbar = 0; hotbar < Inventory.getSelectionSize(); hotbar++) {
                ItemStack held = inventory.getItem(hotbar);
                if (isHotbarSlot(slots.get(first), hotbar) || isHotbarSlot(slots.get(second), hotbar)
                        || !(held.isEmpty() || slots.get(first).mayPlace(held))) {
                    continue;
                }
                for (int slot : new int[]{first, second, first}) {
                    gameMode.handleContainerInput(player.containerMenu.containerId, slots.get(slot).index, hotbar, ContainerInput.SWAP, player);
                }
                return;
            }
        }

        private static boolean isHotbarSlot(Slot slot, int hotbar) {
            return Utils.isPlayerSlot(slot) && slot.getSlotIndex() == hotbar;
        }

        private void click(int slot) {
            gameMode.handleContainerInput(player.containerMenu.containerId, slots.get(slot).index, 0, ContainerInput.PICKUP, player);
        }
    }
}
