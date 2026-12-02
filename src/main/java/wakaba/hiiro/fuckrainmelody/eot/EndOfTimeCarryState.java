package wakaba.hiiro.fuckrainmelody.eot;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import wakaba.hiiro.fuckrainmelody.item.EndOfTimeItem;

import java.util.Map;
import java.util.WeakHashMap;

public final class EndOfTimeCarryState {
    private static final Map<ServerPlayer, Seen> KNOWN = new WeakHashMap<>();
    private record Seen(net.minecraft.resources.ResourceLocation dimension, boolean available) {}

    private EndOfTimeCarryState() {}

    public static boolean available(ServerPlayer player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); ++slot) {
            if (player.getInventory().getItem(slot).getItem() instanceof EndOfTimeItem) return true;
        }
        return false;
    }

    public static void update(ServerPlayer player) {
        boolean available = available(player);
        Seen current = new Seen(player.serverLevel().dimension().location(), available);
        Seen previous = KNOWN.put(player, current);
        if (current.equals(previous)) return;
        var packet = new EndOfTimeNetwork.Availability(current.dimension(), player.getId(), available);
        for (ServerPlayer viewer : player.serverLevel().players()) EndOfTimeNetwork.send(viewer, packet);
    }

    public static void snapshot(ServerPlayer viewer, ServerLevel level) {
        for (ServerPlayer owner : level.players()) {
            EndOfTimeNetwork.send(viewer, new EndOfTimeNetwork.Availability(level.dimension().location(), owner.getId(), available(owner)));
        }
    }
}
