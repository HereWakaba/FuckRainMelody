package wakaba.hiiro.fuckrainmelody.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeClient;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererTimeMixin {
    @Inject(method = {"tick", "tickRain", "renderSnowAndRain"}, at = @At("HEAD"), cancellable = true)
    private void endoftime$environment(CallbackInfo ci) {
        if (EndOfTimeClient.isFrozen()) ci.cancel();
    }

    @ModifyVariable(method = "renderLevel", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float endoftime$worldPartial(float partial) {
        return EndOfTimeClient.worldPartialTick(partial);
    }

    @ModifyVariable(method = "renderEntity", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float endoftime$entityPartial(float partial, Entity entity, double x, double y, double z,
                                        float original, PoseStack pose, MultiBufferSource buffers) {
        if (EndOfTimeClient.isFrozen() && EndOfTimeClient.isExempt(entity)) return net.minecraft.client.Minecraft.getInstance().getFrameTime();
        return EndOfTimeClient.worldPartialTick(partial);
    }
}
