package wakaba.hiiro.fuckrainmelody.mixin;

import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeClient;
import wakaba.hiiro.fuckrainmelody.eot.EndOfTimeState;

@Mixin(Level.class)
public abstract class LevelTimeMixin {
    @Inject(method = {"tickBlockEntities", "updateSkyBrightness"}, at = @At("HEAD"), cancellable = true)
    private void endoftime$blocks(CallbackInfo ci) {
        Level level = (Level) (Object) this;
        if (level.isClientSide ? EndOfTimeClient.isFrozen() : EndOfTimeState.isFrozen(level)) ci.cancel();
    }
}
