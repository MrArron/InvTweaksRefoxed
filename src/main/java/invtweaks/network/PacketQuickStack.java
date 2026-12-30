package invtweaks.network;

import invtweaks.InvTweaksMod;
import invtweaks.util.QuickStack;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

public record PacketQuickStack(boolean fromPlayer, boolean moveAll, String screenClass) implements CustomPacketPayload {
    public static final Type<PacketQuickStack> TYPE = new Type<>(Identifier.fromNamespaceAndPath(InvTweaksMod.MODID, "packet_quick_stack"));
    public static final StreamCodec<ByteBuf, PacketQuickStack> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, PacketQuickStack::fromPlayer,
            ByteBufCodecs.BOOL, PacketQuickStack::moveAll,
            ByteBufCodecs.STRING_UTF8, PacketQuickStack::screenClass,
            PacketQuickStack::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PacketQuickStack payload, ServerPlayer player) {
        try {
            QuickStack.execute(player, payload.fromPlayer(), payload.moveAll(), payload.screenClass());
        } catch (RuntimeException e) {
            InvTweaksMod.LOGGER.error("Failed to quick stack", e);
        }
    }
}
