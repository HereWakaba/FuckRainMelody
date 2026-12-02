package wakaba.hiiro.fuckrainmelody.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.eot.EndOfTimeState;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerPacketTimeMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = {"handleMovePlayer", "handleMoveVehicle"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V", shift = At.Shift.AFTER), cancellable = true)
    private void endoftime$movement(CallbackInfo ci) {
        if (!EndOfTimeState.canTick(player)) ci.cancel();
    }

    @Inject(method = "handleMoveVehicle", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V", shift = At.Shift.AFTER), cancellable = true)
    private void endoftime$vehicle(CallbackInfo ci) {
        if (!EndOfTimeState.canTick(player.getRootVehicle())) ci.cancel();
    }
}
