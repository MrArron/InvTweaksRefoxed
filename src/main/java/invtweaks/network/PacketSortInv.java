package invtweaks.network;

import invtweaks.InvTweaksMod;
import invtweaks.util.Sorting;
import invtweaks.util.Utils;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

public record PacketSortInv(boolean isPlayer, String screenClass) implements CustomPacketPayload {
    public static final Type<PacketSortInv> TYPE = new Type<>(Identifier.fromNamespaceAndPath(InvTweaksMod.MODID, "packet_sort_inv"));
    public static final StreamCodec<ByteBuf, PacketSortInv> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, PacketSortInv::isPlayer,
            ByteBufCodecs.STRING_UTF8, PacketSortInv::screenClass,
            PacketSortInv::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PacketSortInv payload, ServerPlayer player) {
        try {
            Sorting.executeSort(player, payload.isPlayer(), payload.screenClass(), Utils.FALLBACK_COMPARATOR);
        } catch (RuntimeException e) {
            InvTweaksMod.LOGGER.error("Failed to sort inventory", e);
        }
    }
}
