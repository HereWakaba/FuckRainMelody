package wakaba.hiiro.fuckrainmelody.mixin;

import net.minecraft.client.renderer.texture.SpriteContents;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeClient;

@Mixin(SpriteContents.Ticker.class)
public abstract class SpriteTimeMixin {
    @Shadow @Final private SpriteContents this$0;

    @Inject(method = "tickAndUpload", at = @At("HEAD"), cancellable = true)
    private void endoftime$animation(int x, int y, CallbackInfo ci) {
        if (EndOfTimeClient.isFrozen() && !this$0.name().toString().equals("fuckrainmelody:item/endoftime")) ci.cancel();
    }
}
