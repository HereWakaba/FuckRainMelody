package wakaba.hiiro.fuckrainmelody.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.client.ThirdPersonBlockAnim;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeCarry;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeTrails;

@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
    @Shadow private ItemStack mainHandItem;
    @Shadow private ItemStack offHandItem;
    @Shadow private float mainHandHeight;
    @Shadow private float oMainHandHeight;
    @Shadow private float offHandHeight;
    @Shadow private float oOffHandHeight;

    @Shadow
    public abstract void renderItem(LivingEntity entity, ItemStack stack, ItemDisplayContext context,
                                    boolean leftHand, PoseStack poseStack, MultiBufferSource buffer, int light);

    @org.spongepowered.asm.mixin.Unique private boolean endoftime$hideArmsFrame;

    @Inject(method = {"renderPlayerArm", "renderMapHand"}, at = @At("HEAD"), cancellable = true)
    private void endoftime$hideArms(CallbackInfo ci) {
        Player player = Minecraft.getInstance().player;
        if (endoftime$hideArmsFrame || player != null && EndOfTimeCarry.hidesArms(player)) ci.cancel();
    }

    @org.spongepowered.asm.mixin.injection.Redirect(method = "renderHandsWithItems", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionf;)V"))
    private void endoftime$cameraLag(PoseStack pose, org.joml.Quaternionf rotation) {
        if (!wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeView.stableEffects()) pose.mulPose(rotation);
    }

    @Inject(method = "renderHandsWithItems", at = @At("TAIL"))
    private void endoftime$returnBlade(float partialTicks, PoseStack pose, MultiBufferSource.BufferSource buffer,
                                      LocalPlayer player, int light, CallbackInfo ci) {
        EndOfTimeCarry.renderFirstPersonReturn(pose, player, buffer, light);
        endoftime$hideArmsFrame = false;
    }

    @Inject(method = "itemUsed", at = @At("HEAD"), cancellable = true)
    private void killgansword$skipBlockDrop(InteractionHand hand, CallbackInfo ci) {
        Player player = Minecraft.getInstance().player;
        if (player != null && ThirdPersonBlockAnim.holdsEndOfTime(player, hand)) ci.cancel();
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void eot$observeInventory(CallbackInfo ci) {
        Player player = Minecraft.getInstance().player;
        if (player != null) EndOfTimeCarry.get(player);
    }

    @Inject(method = "renderHandsWithItems", at = @At("HEAD"))
    private void killgansword$updatePoseClock(float partialTicks, PoseStack poseStack,
                                              MultiBufferSource.BufferSource bufferSource,
                                              LocalPlayer player, int light, CallbackInfo ci) {
        EndOfTimeCarry.State carry = EndOfTimeCarry.get(player);
        endoftime$hideArmsFrame = EndOfTimeCarry.hidesArms(player) || EndOfTimeCarry.isSword(mainHandItem) || EndOfTimeCarry.isSword(offHandItem);
        ThirdPersonBlockAnim.update(player);
        // The draw path owns equip height so the old cached stack cannot delay or duplicate it.
        if (EndOfTimeCarry.isSword(player.getMainHandItem()) || EndOfTimeCarry.isSword(mainHandItem)) {
            mainHandItem = player.getMainHandItem();
            if (carry.drawing(InteractionHand.MAIN_HAND)) mainHandHeight = oMainHandHeight = 1;
        }
        if (EndOfTimeCarry.isSword(player.getOffhandItem()) || EndOfTimeCarry.isSword(offHandItem)) {
            offHandItem = player.getOffhandItem();
            if (carry.drawing(InteractionHand.OFF_HAND)) offHandHeight = oOffHandHeight = 1;
        }
    }

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void killgansword$renderEndOfTime(AbstractClientPlayer player, float partialTicks, float pitch,
                                              InteractionHand hand, float vanillaSwing, ItemStack stack,
                                              float equippedProgress, PoseStack poseStack,
                                              MultiBufferSource buffer, int light, CallbackInfo ci) {
        if (!EndOfTimeCarry.isSword(stack)) return;
        ci.cancel();
        if (player.isScoping() || !EndOfTimeCarry.isSword(player.getItemInHand(hand))) return;
        stack = player.getItemInHand(hand); // Preserve the live held stack's NBT.
        HumanoidArm arm = EndOfTimeCarry.arm(player, hand);
        boolean left = arm == HumanoidArm.LEFT;
        float side = left ? -1.0F : 1.0F;
        EndOfTimeCarry.State carry = EndOfTimeCarry.get(player);
        boolean drawing = carry.drawing(hand);
        ThirdPersonBlockAnim.HandState animation = ThirdPersonBlockAnim.get(player).hand(hand);
        ThirdPersonBlockAnim.Pose attack = animation.attackPose;
        ThirdPersonBlockAnim.Pose block = animation.blockPose;
        Matrix4f root = new Matrix4f(poseStack.last().pose());

        poseStack.pushPose();
        EndOfTimeTrails.begin(player, hand, true, drawing);
        try {
            // Draw progress controls equip height to prevent the vanilla cache from causing a second drop.
            float equip = drawing ? equippedProgress * carry.blend() : equippedProgress;
            poseStack.translate(side * (0.56F + attack.x.value),
                    -0.52F - 0.6F * equip + attack.y.value, -0.72F + attack.z.value);
            poseStack.mulPose(Axis.YP.rotationDegrees(side * attack.yaw.value));
            poseStack.mulPose(Axis.ZP.rotationDegrees(side * attack.roll.value));
            poseStack.mulPose(Axis.XP.rotationDegrees(attack.pitch.value));
            poseStack.mulPose(Axis.YP.rotationDegrees(side * animation.attackEndYaw.value));
            poseStack.translate(side * block.x.value, block.y.value, block.z.value);
            poseStack.mulPose(Axis.YP.rotationDegrees(side * block.yaw.value));
            poseStack.mulPose(Axis.XP.rotationDegrees(block.pitch.value));
            poseStack.mulPose(Axis.ZP.rotationDegrees(side * block.roll.value));
            ItemDisplayContext display = left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
            if (drawing) {
                EndOfTimeCarry.firstPerson(poseStack, player, hand, root, stack, left);
                display = ItemDisplayContext.NONE;
            }
            this.renderItem(player, stack, display, left, poseStack, buffer, light);
        } finally {
            EndOfTimeTrails.end();
            poseStack.popPose();
        }
    }
}
