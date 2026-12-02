package wakaba.hiiro.fuckrainmelody.mixin;

import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeClient;

@Mixin(LightTexture.class)
public abstract class LightTextureTimeMixin {
    @Inject(method = {"tick", "updateLightTexture"}, at = @At("HEAD"), cancellable = true)
    private void endoftime$light(CallbackInfo ci) {
        if (EndOfTimeClient.isFrozen()) ci.cancel();
    }
}
