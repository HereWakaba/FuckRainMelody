package wakaba.hiiro.fuckrainmelody.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeDrop;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeSword;

@Mixin(ItemEntityRenderer.class)
public abstract class ItemEntityEndOfTimeMixin extends EntityRenderer<ItemEntity> {
    @Shadow @Final private ItemRenderer itemRenderer;

    protected ItemEntityEndOfTimeMixin(EntityRendererProvider.Context context) {
        super(context);
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/item/ItemEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"), cancellable = true)
    private void endoftime$drop(ItemEntity entity, float yaw, float partialTick, PoseStack pose,
                                MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (!EndOfTimeSword.isSword(entity.getItem())) return;
        EndOfTimeDrop.render(entity, partialTick, pose, buffers, light, itemRenderer);
        super.render(entity, yaw, partialTick, pose, buffers, light);
        ci.cancel();
    }
}
