package invtweaks.events;

import invtweaks.InvTweaksMod;
import invtweaks.config.InvTweaksConfig;
import invtweaks.util.ClientUtils;
import invtweaks.util.Sorting;
import invtweaks.util.ToolReplacement;
import invtweaks.util.Utils;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * Replaces broken tools on servers without the mod. {@link ServerEvents} takes care of it everywhere else.
 * <p>
 * The server announces a broken tool just before it empties the slot, and the client answers that by playing the
 * tool's break sound at the player. That tells a broken tool apart from one that was dropped or moved.
 */
@EventBusSubscriber(modid = InvTweaksMod.MODID, value = Dist.CLIENT)
public class ClientToolRefill {
    private static final int EXPIRY_TICKS = 40;
    private static final double SAME_POSITION = 0.01;

    private record Broken(ItemStack stack, int expires) {
    }

    private static final Map<Integer, Broken> brokenSlots = new HashMap<>();

    private ClientToolRefill() {
    }

    @SubscribeEvent
    public static void onPlaySound(PlaySoundEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        SoundInstance sound = event.getOriginalSound();
        if (player == null || sound == null || player.distanceToSqr(sound.getX(), sound.getY(), sound.getZ()) > SAME_POSITION) {
            return;
        }
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            Holder<SoundEvent> breakSound = held.get(DataComponents.BREAK_SOUND);
            if (held.isDamageableItem() && breakSound != null && breakSound.value().location().equals(sound.getIdentifier())) {
                int slot = hand == InteractionHand.MAIN_HAND ? player.getInventory().getSelectedSlot() : Inventory.SLOT_OFFHAND;
                brokenSlots.put(slot, new Broken(held.copy(), player.tickCount + EXPIRY_TICKS));
            }
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (brokenSlots.isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.gameMode == null || !player.isAlive() || player.isSpectator()
                || !InvTweaksConfig.getPlayerAutoRefill(player) || ClientUtils.serverConnectionExists()) {
            brokenSlots.clear();
            return;
        }
        Iterator<Map.Entry<Integer, Broken>> it = brokenSlots.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, Broken> entry = it.next();
            Broken broken = entry.getValue();
            if (player.getInventory().getItem(entry.getKey()).isEmpty()) {
                it.remove();
                replace(player, minecraft.gameMode, entry.getKey(), broken.stack());
            } else if (player.tickCount > broken.expires() || player.tickCount < broken.expires() - EXPIRY_TICKS) {
                it.remove();
            }
        }
    }

    private static void replace(LocalPlayer player, MultiPlayerGameMode gameMode, int target, ItemStack broken) {
        if (player.containerMenu != player.inventoryMenu || !player.containerMenu.getCarried().isEmpty()
                || InvTweaksConfig.isAutoRefillExcluded(player, broken)) {
            return;
        }
        IntList frozen = InvTweaksConfig.getPlayerRules(player).sortedSlots("/FROZEN");
        if (Sorting.isLocked(frozen, target)) {
            return;
        }
        Inventory inventory = player.getInventory();
        int source = ToolReplacement.find(broken,
                IntStream.range(0, Inventory.INVENTORY_SIZE).filter(slot -> slot != target && !Sorting.isLocked(frozen, slot)),
                inventory::getItem);
        if (source < 0) {
            return;
        }
        player.inventoryMenu.slots.stream()
                .filter(slot -> Utils.isPlayerSlot(slot) && slot.getSlotIndex() == source)
                .mapToInt(slot -> slot.index)
                .findFirst()
                .ifPresent(index -> gameMode.handleContainerInput(player.inventoryMenu.containerId, index, target, ContainerInput.SWAP, player));
    }
}
