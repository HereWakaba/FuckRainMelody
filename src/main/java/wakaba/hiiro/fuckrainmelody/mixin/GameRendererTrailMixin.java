package wakaba.hiiro.fuckrainmelody.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeCarry;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeTrails;

@Mixin(GameRenderer.class)
public abstract class GameRendererTrailMixin {
    @Shadow @Final private Camera mainCamera;

    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lcom/mojang/blaze3d/vertex/PoseStack;FJZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;)V",
            shift = At.Shift.BEFORE))
    private void eot$finalView(float partialTick, long nanoTime, PoseStack pose, CallbackInfo ci) {
        wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeView.captureWorld(pose, mainCamera);
        EndOfTimeTrails.captureWorld(pose, mainCamera);
    }

    @Inject(method = "renderItemInHand", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderHandsWithItems(FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;Lnet/minecraft/client/player/LocalPlayer;I)V",
            shift = At.Shift.BEFORE))
    private void eot$handProjection(PoseStack pose, Camera camera, float partialTick, CallbackInfo ci) {
        wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeView.beginHands();
        EndOfTimeTrails.captureHandProjection();
    }

    @Inject(method = "renderItemInHand", at = @At("TAIL"))
    private void eot$handTrails(PoseStack pose, Camera camera, float partialTick, CallbackInfo ci) {
        Minecraft.getInstance().renderBuffers().bufferSource().endBatch();
        EndOfTimeTrails.drawFirstPerson();
        wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeView.endHands();
    }

    @Inject(method = "resetData", at = @At("RETURN"))
    private void eot$clearCarryTrails(CallbackInfo ci) {
        EndOfTimeCarry.reset();
        EndOfTimeTrails.reset();
    }
}
