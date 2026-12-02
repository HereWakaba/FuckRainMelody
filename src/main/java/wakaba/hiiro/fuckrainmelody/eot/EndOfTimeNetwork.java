package wakaba.hiiro.fuckrainmelody.eot;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import wakaba.hiiro.fuckrainmelody.Fuckrainmelody;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeClient;

public final class EndOfTimeNetwork {
    private static final String VERSION = "3";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(Fuckrainmelody.MODID, "endoftime"), () -> VERSION, VERSION::equals, VERSION::equals);

    private EndOfTimeNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(State.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(State::encode).decoder(State::decode)
                .consumerMainThread((packet, context) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                        () -> () -> EndOfTimeClient.acceptState(packet.dimension(), packet.owners(), packet.released())))
                .add();
        CHANNEL.messageBuilder(Availability.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Availability::encode).decoder(Availability::decode)
                .consumerMainThread((packet, context) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                        () -> () -> EndOfTimeClient.acceptAvailability(packet.dimension(), packet.owner(), packet.available())))
                .add();
    }

    public static void send(ServerPlayer player, Availability packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    public static void send(ServerPlayer player, State packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    public record Availability(ResourceLocation dimension, int owner, boolean available) {
        private void encode(FriendlyByteBuf buffer) {
            buffer.writeResourceLocation(dimension);
            buffer.writeVarInt(owner);
            buffer.writeBoolean(available);
        }

        private static Availability decode(FriendlyByteBuf buffer) {
            return new Availability(buffer.readResourceLocation(), buffer.readVarInt(), buffer.readBoolean());
        }
    }

    public record State(ResourceLocation dimension, int[] owners, boolean released) {
        private void encode(FriendlyByteBuf buffer) {
            buffer.writeResourceLocation(dimension);
            buffer.writeVarIntArray(owners);
            buffer.writeBoolean(released);
        }

        private static State decode(FriendlyByteBuf buffer) {
            return new State(buffer.readResourceLocation(), buffer.readVarIntArray(1024), buffer.readBoolean());
        }
    }
}
