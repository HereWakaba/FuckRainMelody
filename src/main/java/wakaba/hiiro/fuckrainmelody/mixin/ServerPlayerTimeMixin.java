package wakaba.hiiro.fuckrainmelody.mixin;

import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.eot.EndOfTimeState;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerTimeMixin {
    @Inject(method = {"tick", "doTick"}, at = @At("HEAD"), cancellable = true)
    private void endoftime$player(CallbackInfo ci) {
        if (!EndOfTimeState.canTick((ServerPlayer) (Object) this)) ci.cancel();
    }
}
