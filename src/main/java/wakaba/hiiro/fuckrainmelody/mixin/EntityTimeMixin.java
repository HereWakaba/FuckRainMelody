package wakaba.hiiro.fuckrainmelody.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.eot.EndOfTimeState;

@Mixin(Entity.class)
public abstract class EntityTimeMixin {
    @Inject(method = "move", at = @At("HEAD"), cancellable = true)
    private void endoftime$move(MoverType type, Vec3 movement, CallbackInfo ci) {
        if (!EndOfTimeState.canTick((Entity) (Object) this)) ci.cancel();
    }

    @Inject(method = "push(DDD)V", at = @At("HEAD"), cancellable = true)
    private void endoftime$impulse(double x, double y, double z, CallbackInfo ci) {
        if (!EndOfTimeState.canTick((Entity) (Object) this)) ci.cancel();
    }

    @Inject(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void endoftime$collision(Entity other, CallbackInfo ci) {
        if (!EndOfTimeState.canTick((Entity) (Object) this) || !EndOfTimeState.canTick(other)) ci.cancel();
    }
}
