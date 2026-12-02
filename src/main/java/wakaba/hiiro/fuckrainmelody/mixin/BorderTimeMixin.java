package wakaba.hiiro.fuckrainmelody.mixin;

import net.minecraft.world.level.border.WorldBorder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import wakaba.hiiro.fuckrainmelody.eot.EndOfTimeBorderClock;

@Mixin(WorldBorder.MovingBorderExtent.class)
public abstract class BorderTimeMixin implements EndOfTimeBorderClock.Lerp {
    @Shadow @Final private WorldBorder this$0;
    @Shadow @Final @Mutable private long lerpBegin;
    @Shadow @Final @Mutable private long lerpEnd;

    @Redirect(method = {"<init>", "getSize", "getLerpRemainingTime"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/Util;getMillis()J"))
    private long endoftime$time() {
        return EndOfTimeBorderClock.time(this$0);
    }

    @Override
    public void endoftime$shift(long millis) {
        lerpBegin += millis;
        lerpEnd += millis;
    }
}
