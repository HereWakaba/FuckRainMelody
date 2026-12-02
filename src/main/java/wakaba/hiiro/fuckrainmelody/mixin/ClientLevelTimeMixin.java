package wakaba.hiiro.fuckrainmelody.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.border.WorldBorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeClient;

@Mixin(ClientLevel.class)
public abstract class ClientLevelTimeMixin {
    @Inject(method = "tickTime", at = @At("HEAD"), cancellable = true)
    private void endoftime$time(CallbackInfo ci) {
        if (EndOfTimeClient.isFrozen()) ci.cancel();
    }

    @Inject(method = "animateTick", at = @At("HEAD"), cancellable = true)
    private void endoftime$ambient(int x, int y, int z, CallbackInfo ci) {
        if (EndOfTimeClient.isFrozen()) ci.cancel();
    }

    @Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
    private void endoftime$entity(Entity entity, CallbackInfo ci) {
        if (!EndOfTimeClient.canTick(entity)) {
            for (Entity passenger : entity.getPassengers()) ((ClientLevel) (Object) this).tickPassenger(entity, passenger);
            ci.cancel();
        }
    }

    @Inject(method = "tickPassenger", at = @At("HEAD"), cancellable = true)
    private void endoftime$passenger(Entity vehicle, Entity entity, CallbackInfo ci) {
        if (!EndOfTimeClient.canTick(entity)) {
            for (Entity passenger : entity.getPassengers()) ((ClientLevel) (Object) this).tickPassenger(entity, passenger);
            ci.cancel();
        }
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/border/WorldBorder;tick()V"))
    private void endoftime$border(WorldBorder border) {
        if (!EndOfTimeClient.isFrozen()) border.tick();
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;setSkyFlashTime(I)V"))
    private void endoftime$skyFlash(ClientLevel level, int time) {
        if (!EndOfTimeClient.isFrozen()) level.setSkyFlashTime(time);
    }
}
