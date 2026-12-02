package wakaba.hiiro.fuckrainmelody.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeCarry;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeTrails;

@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerCarryMixin<T extends LivingEntity, M extends EntityModel<T> & ArmedModel> extends RenderLayer<T, M> {
    @Shadow @Final private ItemInHandRenderer itemInHandRenderer;

    public ItemInHandLayerCarryMixin(RenderLayerParent<T, M> parent) { super(parent); }

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void eot$drawFromBack(LivingEntity entity, ItemStack stack, ItemDisplayContext display, HumanoidArm side,
                                 PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (!(entity instanceof AbstractClientPlayer player) || !EndOfTimeCarry.isSword(stack)) return;
        InteractionHand hand = side == player.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        if (!EndOfTimeCarry.get(player).drawing(hand) || !(getParentModel() instanceof HumanoidModel<?> humanoid)) return;
        // HEAD pose is still the model root, not the vanilla hand pose.
        ci.cancel();
        pose.pushPose();
        EndOfTimeTrails.begin(player, hand, false, true);
        try {
            EndOfTimeCarry.multiply(pose, EndOfTimeCarry.drawMatrix(player, humanoid, stack, hand, pose));
            // NONE avoids applying the already interpolated display transform twice.
            itemInHandRenderer.renderItem(player, stack, ItemDisplayContext.NONE, side == HumanoidArm.LEFT, pose, buffers, light);
        } finally {
            EndOfTimeTrails.end();
            pose.popPose();
        }
    }

    @Redirect(method = "renderArmWithItem", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void eot$heldTrailOwner(ItemInHandRenderer renderer, LivingEntity owner, ItemStack stack,
                                    ItemDisplayContext display, boolean left, PoseStack pose,
                                    MultiBufferSource buffers, int light) {
        HumanoidArm side = left ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
        InteractionHand hand = side == owner.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        EndOfTimeTrails.begin(owner, hand, false, false);
        try { renderer.renderItem(owner, stack, display, left, pose, buffers, light); }
        finally { EndOfTimeTrails.end(); }
    }
}
