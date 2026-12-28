package invtweaks.network;

import invtweaks.InvTweaksMod;
import invtweaks.util.SortLayout;
import invtweaks.util.Sorting;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * Sorts the open container in columns or rows. Separate from {@link PacketSortOrdered} so that clients and servers
 * with different versions of the mod still understand each other.
 */
public record PacketSortLayout(boolean columns, String screenClass, List<Integer> ranks) implements CustomPacketPayload {
    private static final int MAX_RANKS = 4096;

    public static final Type<PacketSortLayout> TYPE = new Type<>(Identifier.fromNamespaceAndPath(InvTweaksMod.MODID, "packet_sort_layout"));
    public static final StreamCodec<ByteBuf, PacketSortLayout> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, PacketSortLayout::columns,
            ByteBufCodecs.STRING_UTF8, PacketSortLayout::screenClass,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(MAX_RANKS)), PacketSortLayout::ranks,
            PacketSortLayout::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PacketSortLayout payload, IPayloadContext context) {
        context.enqueueWork(() -> Sorting.executeSort(
                        context.player(),
                        false,
                        payload.screenClass(),
                        Sorting.orderFromRanks(context.player(), false, payload.ranks()),
                        payload.columns() ? SortLayout.COLUMNS : SortLayout.ROWS))
                .exceptionally(e -> {
                    InvTweaksMod.LOGGER.error("Failed to sort inventory", e);
                    return null;
                });
    }
}
