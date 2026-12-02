package wakaba.hiiro.fuckrainmelody.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeView;

@Mixin(GameRenderer.class)
public abstract class GameRendererViewMixin {
    @Redirect(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;getProjectionMatrix(D)Lorg/joml/Matrix4f;", ordinal = 0))
    private Matrix4f endoftime$unbobbedProjection(GameRenderer renderer, double fov) {
        return EndOfTimeView.captureProjection(renderer.getProjectionMatrix(fov));
    }

    @ModifyArg(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;resetProjectionMatrix(Lorg/joml/Matrix4f;)V"), index = 0)
    private Matrix4f endoftime$stableWorld(Matrix4f projection) {
        return EndOfTimeView.worldProjection(projection);
    }

    @Redirect(method = "renderItemInHand", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;bobView(Lcom/mojang/blaze3d/vertex/PoseStack;F)V"))
    private void endoftime$handBob(GameRenderer renderer, PoseStack pose, float partialTick) {
        if (!EndOfTimeView.stableEffects()) renderer.bobView(pose, partialTick);
    }

    @Redirect(method = "renderItemInHand", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;bobHurt(Lcom/mojang/blaze3d/vertex/PoseStack;F)V"))
    private void endoftime$handHurt(GameRenderer renderer, PoseStack pose, float partialTick) {
        if (!EndOfTimeView.stableEffects()) renderer.bobHurt(pose, partialTick);
    }
}
