package invtweaks.events;

import invtweaks.InvTweaksMod;
import invtweaks.config.InvTweaksConfig;
import invtweaks.util.Sorting;
import invtweaks.util.ToolReplacement;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.stream.IntStream;

@EventBusSubscriber(modid = InvTweaksMod.MODID)
public class ServerEvents {
    private ServerEvents() {
    }

    private static final Map<Player, EnumMap<InteractionHand, ItemStack>> itemsCache = new WeakHashMap<>();
    private static final Map<Player, Object2IntMap<Item>> usedCache = new WeakHashMap<>();

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !InvTweaksConfig.getPlayerAutoRefill(player)) {
            return;
        }
        EnumMap<InteractionHand, ItemStack> cached = itemsCache.computeIfAbsent(player, k -> new EnumMap<>(InteractionHand.class));
        Object2IntMap<Item> ucached = usedCache.computeIfAbsent(player, k -> new Object2IntOpenHashMap<>());
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack last = cached.get(hand);
            if (last != null && player.getItemInHand(hand).isEmpty()
                    && player.getStats().getValue(Stats.ITEM_USED.get(last.getItem())) > ucached.getOrDefault(last.getItem(), Integer.MAX_VALUE)) {
                searchForSubstitute(player, hand, last);
            }
            ItemStack held = player.getItemInHand(hand);
            cached.put(hand, held.isEmpty() ? null : held.copy());
            if (!held.isEmpty()) {
                ucached.put(held.getItem(), player.getStats().getValue(Stats.ITEM_USED.get(held.getItem())));
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        InvTweaksConfig.clearPlayer(event.getEntity());
    }

    private static void searchForSubstitute(Player ent, InteractionHand hand, ItemStack used) {
        if (InvTweaksConfig.isAutoRefillExcluded(ent, used)) {
            return;
        }

        IntList frozen = InvTweaksConfig.getPlayerRules(ent).sortedSlots("/FROZEN");
        Inventory inv = ent.getInventory();
        if (Sorting.isLocked(frozen, inv.getSelectedSlot())) {
            return;
        }

        if (used.isDamageableItem()) {
            int replacement = ToolReplacement.find(used,
                    IntStream.range(0, Inventory.INVENTORY_SIZE).filter(slot -> !Sorting.isLocked(frozen, slot)),
                    inv::getItem);
            if (replacement >= 0) {
                ent.setItemInHand(hand, inv.removeItemNoUpdate(replacement));
            }
            return;
        }

        for (int i = 0; i <= Inventory.SLOT_OFFHAND; ++i) {
            if (Sorting.isLocked(frozen, i) || (i >= Inventory.INVENTORY_SIZE && i < Inventory.SLOT_OFFHAND)) {
                continue;
            }
            if (inv.getItem(i).is(used.getItem())) {
                ent.setItemInHand(hand, inv.removeItemNoUpdate(i));
                return;
            }
        }
    }
}
