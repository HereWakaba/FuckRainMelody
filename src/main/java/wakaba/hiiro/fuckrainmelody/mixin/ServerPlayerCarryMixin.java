package wakaba.hiiro.fuckrainmelody.mixin;

import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.eot.EndOfTimeCarryState;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerCarryMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void endoftime$availability(CallbackInfo ci) {
        EndOfTimeCarryState.update((ServerPlayer) (Object) this);
    }
}
