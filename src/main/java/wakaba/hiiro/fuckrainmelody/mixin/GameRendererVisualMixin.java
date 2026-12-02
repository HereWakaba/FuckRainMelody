package wakaba.hiiro.fuckrainmelody.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeVisuals;

@Mixin(GameRenderer.class)
public abstract class GameRendererVisualMixin {
    @Shadow @Final private Camera mainCamera;
    @Unique private Matrix4f eot$levelProjection;

    @ModifyArg(method = "renderLevel", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lcom/mojang/blaze3d/vertex/PoseStack;FJZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;)V"), index = 7)
    private Matrix4f eot$actualProjection(Matrix4f projection) {
        Matrix4f selected = wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeView.worldProjection(projection);
        eot$levelProjection = new Matrix4f(selected);
        return selected;
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void eot$visualFrame(float partialTick, long nanoTime, boolean renderLevel, CallbackInfo ci) {
        EndOfTimeVisuals.beginVisualFrame();
    }

    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void eot$clearLightning(float partialTick, long nanoTime, PoseStack pose, CallbackInfo ci) {
        wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeView.beginFrame();
        EndOfTimeVisuals.beginWorldFrame();
    }

    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lcom/mojang/blaze3d/vertex/PoseStack;FJZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;)V",
            shift = At.Shift.AFTER))
    private void eot$world(float partialTick, long nanoTime, PoseStack pose, CallbackInfo ci) {
        wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeView.endWorld();
        EndOfTimeVisuals.world(pose, mainCamera, eot$levelProjection, partialTick);
    }

    @Inject(method = "resetData", at = @At("RETURN"))
    private void eot$releaseTargets(CallbackInfo ci) {
        EndOfTimeVisuals.invalidateTargets();
    }
}
