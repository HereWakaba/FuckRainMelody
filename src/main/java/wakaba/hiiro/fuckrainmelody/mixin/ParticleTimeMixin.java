package wakaba.hiiro.fuckrainmelody.mixin;

import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeClient;

@Mixin(ParticleEngine.class)
public abstract class ParticleTimeMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void endoftime$particles(CallbackInfo ci) {
        if (EndOfTimeClient.isFrozen()) ci.cancel();
    }

    @ModifyVariable(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;Lnet/minecraft/client/renderer/LightTexture;Lnet/minecraft/client/Camera;FLnet/minecraft/client/renderer/culling/Frustum;)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 0, remap = false)
    private float endoftime$partial(float partial) {
        return EndOfTimeClient.worldPartialTick(partial);
    }
}
