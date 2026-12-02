package wakaba.hiiro.fuckrainmelody.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeClient;

@Mixin(ClientPacketListener.class)
public abstract class ClientPacketTimeMixin {
    @Redirect(method = "handleMoveEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;lerpTo(DDDFFIZ)V"))
    private void endoftime$move(Entity entity, double x, double y, double z, float yaw, float pitch, int steps, boolean teleport,
                                net.minecraft.network.protocol.game.ClientboundMoveEntityPacket packet) {
        EndOfTimeClient.move(entity, x, y, z, yaw, pitch, steps, teleport, packet.hasPosition(), packet.hasRotation());
    }

    @Redirect(method = "handleTeleportEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;lerpTo(DDDFFIZ)V"))
    private void endoftime$teleport(Entity entity, double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        EndOfTimeClient.move(entity, x, y, z, yaw, pitch, steps, teleport, true, true);
    }

    @Redirect(method = "handleRotateMob", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;lerpHeadTo(FI)V"))
    private void endoftime$head(Entity entity, float yaw, int steps) {
        EndOfTimeClient.head(entity, yaw, steps);
    }

    @Redirect(method = "handleSetEntityMotion", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;lerpMotion(DDD)V"))
    private void endoftime$motion(Entity entity, double x, double y, double z) {
        EndOfTimeClient.motion(entity, x, y, z);
    }

    @Redirect(method = "handleSetEntityData", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/syncher/SynchedEntityData;assignValues(Ljava/util/List;)V"))
    private void endoftime$metadata(net.minecraft.network.syncher.SynchedEntityData data,
                                    java.util.List<net.minecraft.network.syncher.SynchedEntityData.DataValue<?>> values) {
        EndOfTimeClient.metadata(data, values);
    }

    @Redirect(method = {"handleMoveEntity", "handleTeleportEntity"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;setOnGround(Z)V"))
    private void endoftime$ground(Entity entity, boolean grounded) {
        EndOfTimeClient.ground(entity, grounded);
    }

    @Redirect(method = "handleSetTime", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;setGameTime(J)V"))
    private void endoftime$time(ClientLevel level, long time) {
        if (!EndOfTimeClient.isFrozen()) level.setGameTime(time);
    }

    @Redirect(method = "handleSetTime", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;setDayTime(J)V"))
    private void endoftime$day(ClientLevel level, long time) {
        if (!EndOfTimeClient.isFrozen()) level.setDayTime(time);
    }
}
