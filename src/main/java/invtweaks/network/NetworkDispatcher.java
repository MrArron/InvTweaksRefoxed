package invtweaks.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.BiConsumer;

public class NetworkDispatcher {
    private static final int MAX_SIZE = 1 << 20;

    private NetworkDispatcher() {
    }

    public static void register() {
        toServer(PacketSortInv.TYPE, PacketSortInv.CODEC, PacketSortInv::handle);
        toServer(PacketSortOrdered.TYPE, PacketSortOrdered.CODEC, PacketSortOrdered::handle);
        toServer(PacketSortLayout.TYPE, PacketSortLayout.CODEC, PacketSortLayout::handle);
        toServer(PacketQuickStack.TYPE, PacketQuickStack.CODEC, PacketQuickStack::handle);
        toServer(PacketUpdateConfig.TYPE, PacketUpdateConfig.CODEC, PacketUpdateConfig::handle);
    }

    // Fabric runs the handlers on the server thread
    private static <T extends CustomPacketPayload> void toServer(
            CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec, BiConsumer<T, ServerPlayer> handler) {
        PayloadTypeRegistry.serverboundPlay().registerLarge(type, codec, MAX_SIZE);
        ServerPlayNetworking.registerGlobalReceiver(type, (payload, context) -> handler.accept(payload, context.player()));
    }
}
