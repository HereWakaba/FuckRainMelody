package wakaba.hiiro.fuckrainmelody.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.network.protocol.game.ClientboundTakeItemEntityPacket;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeCarry;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeClient;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeDrop;

@Mixin(ClientPacketListener.class)
public abstract class ClientPickupMixin {
    @Inject(method = "handleTakeItemEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/util/thread/BlockableEventLoop;)V", shift = At.Shift.AFTER))
    private void endoftime$pickup(ClientboundTakeItemEntityPacket packet, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || packet.getAmount() <= 0) return;
        if (mc.level.getEntity(packet.getItemId()) instanceof ItemEntity item && EndOfTimeCarry.isSword(item.getItem())
                && mc.level.getEntity(packet.getPlayerId()) instanceof Player player) {
            EndOfTimeCarry.pickup(player, item.getItem(), EndOfTimeDrop.pickupPose(item, EndOfTimeClient.worldPartialTick(mc.getFrameTime())));
        }
    }

    @Redirect(method = "handleTakeItemEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleEngine;add(Lnet/minecraft/client/particle/Particle;)V"))
    private void endoftime$noVanillaPickup(ParticleEngine particles, Particle particle, ClientboundTakeItemEntityPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getEntity(packet.getItemId()) instanceof ItemEntity item
                && EndOfTimeCarry.isSword(item.getItem())) return;
        particles.add(particle);
    }
}
