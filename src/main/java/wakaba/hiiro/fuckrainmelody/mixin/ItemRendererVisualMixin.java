package wakaba.hiiro.fuckrainmelody.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeSword;

@Mixin(ItemRenderer.class)
public abstract class ItemRendererVisualMixin {
    @Inject(method = "render", at = @At(value = "INVOKE", target =
            "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V", ordinal = 1, shift = At.Shift.BEFORE))
    private void eot$silhouette(ItemStack stack, ItemDisplayContext context, boolean leftHand,
                                PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                                BakedModel model, CallbackInfo ci) {
        // Camera transforms and -0.5 translation have already been applied in every context.
        EndOfTimeSword.render(stack, context, pose, buffers);
        wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeTrails.sample(stack, context, pose);
        wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeCarry.sample(stack, context, pose);
    }
}
