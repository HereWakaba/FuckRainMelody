package wakaba.hiiro.fuckrainmelody.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.players.SleepStatus;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import net.minecraft.world.entity.raid.Raids;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.entity.EntityTickList;
import net.minecraft.world.ticks.LevelTicks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.eot.EndOfTimeState;

import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

@Mixin(ServerLevel.class)
public abstract class ServerLevelTimeMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void endoftime$reconcile(BooleanSupplier budget, CallbackInfo ci) {
        EndOfTimeState.reconcile((ServerLevel) (Object) this);
    }

    @Inject(method = {"advanceWeatherCycle", "tickTime", "runBlockEvents"}, at = @At("HEAD"), cancellable = true)
    private void endoftime$worldClock(CallbackInfo ci) {
        if (EndOfTimeState.isFrozen((ServerLevel) (Object) this)) ci.cancel();
    }

    @Inject(method = "tickChunk", at = @At("HEAD"), cancellable = true)
    private void endoftime$randomTicks(LevelChunk chunk, int speed, CallbackInfo ci) {
        if (EndOfTimeState.isFrozen((ServerLevel) (Object) this)) ci.cancel();
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/border/WorldBorder;tick()V"))
    private void endoftime$border(WorldBorder border) {
        if (!EndOfTimeState.isFrozen((ServerLevel) (Object) this)) border.tick();
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/players/SleepStatus;areEnoughSleeping(I)Z"))
    private boolean endoftime$sleep(SleepStatus status, int percentage) {
        return !EndOfTimeState.isFrozen((ServerLevel) (Object) this) && status.areEnoughSleeping(percentage);
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/ticks/LevelTicks;tick(JILjava/util/function/BiConsumer;)V"))
    private <T> void endoftime$scheduledTicks(LevelTicks<T> ticks, long time, int count, BiConsumer<net.minecraft.core.BlockPos, T> action) {
        if (!EndOfTimeState.isFrozen((ServerLevel) (Object) this)) ticks.tick(time, count, action);
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/raid/Raids;tick()V"))
    private void endoftime$raids(Raids raids) {
        if (!EndOfTimeState.isFrozen((ServerLevel) (Object) this)) raids.tick();
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/dimension/end/EndDragonFight;tick()V"))
    private void endoftime$dragon(EndDragonFight fight) {
        if (!EndOfTimeState.isFrozen((ServerLevel) (Object) this)) fight.tick();
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/entity/EntityTickList;forEach(Ljava/util/function/Consumer;)V"))
    private void endoftime$entities(EntityTickList entities, Consumer<Entity> tick) {
        entities.forEach(entity -> {
            if (EndOfTimeState.canTick(entity)) tick.accept(entity);
            else if (!entity.isRemoved() && !entity.isPassenger()) {
                for (Entity passenger : entity.getPassengers()) ((ServerLevel) (Object) this).tickPassenger(entity, passenger);
            }
        });
    }

    @Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
    private void endoftime$entity(Entity entity, CallbackInfo ci) {
        if (!EndOfTimeState.canTick(entity)) ci.cancel();
    }

    @Inject(method = "tickPassenger", at = @At("HEAD"), cancellable = true)
    private void endoftime$passenger(Entity vehicle, Entity entity, CallbackInfo ci) {
        if (!EndOfTimeState.canTick(entity)) {
            for (Entity passenger : entity.getPassengers()) ((ServerLevel) (Object) this).tickPassenger(entity, passenger);
            ci.cancel();
        }
    }
}
