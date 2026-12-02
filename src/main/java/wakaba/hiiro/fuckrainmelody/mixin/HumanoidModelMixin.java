package wakaba.hiiro.fuckrainmelody.mixin;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.client.ThirdPersonBlockAnim;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeCarry;

@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
    @Shadow
    @Final
    public ModelPart rightArm;

    @Shadow
    @Final
    public ModelPart leftArm;

    @Shadow
    @Final
    public ModelPart head;

    @Shadow
    public HumanoidModel.ArmPose rightArmPose;

    @Shadow
    public HumanoidModel.ArmPose leftArmPose;

    @Inject(method = "setupAnim", at = @At("HEAD"))
    private void killgansword$updatePoseClock(LivingEntity entity, float limbSwing, float limbSwingAmount,
                                              float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (entity instanceof Player player) {
            EndOfTimeCarry.get(player);
            ThirdPersonBlockAnim.update(player);
        }
    }

    @Inject(method = "setupAnim", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/HumanoidModel;setupAttackAnimation(Lnet/minecraft/world/entity/LivingEntity;F)V"))
    private void killgansword$canonicalItemArms(LivingEntity entity, float limbSwing, float limbSwingAmount,
                                               float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (!(entity instanceof Player player)) {
            return;
        }
        // A shared ITEM baseline avoids jumping between vanilla use and swing poses.
        this.killgansword$canonicalArm(player, InteractionHand.MAIN_HAND, limbSwing, limbSwingAmount);
        this.killgansword$canonicalArm(player, InteractionHand.OFF_HAND, limbSwing, limbSwingAmount);
    }

    @Unique
    private void killgansword$canonicalArm(Player player, InteractionHand hand, float limbSwing, float limbSwingAmount) {
        if (!ThirdPersonBlockAnim.holdsEndOfTime(player, hand)) {
            return;
        }
        HumanoidArm side = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        HumanoidModel.ArmPose pose = side == HumanoidArm.RIGHT ? this.rightArmPose : this.leftArmPose;
        if ((pose != HumanoidModel.ArmPose.ITEM && pose != HumanoidModel.ArmPose.BLOCK)
                || this.killgansword$otherHandOwnsPose(side)) {
            return;
        }
        float flightScale = 1.0F;
        if (player.getFallFlyingTicks() > 4) {
            flightScale = (float) player.getDeltaMovement().lengthSqr() / 0.2F;
            flightScale = Math.max(1.0F, flightScale * flightScale * flightScale);
        }
        ModelPart arm = side == HumanoidArm.RIGHT ? this.rightArm : this.leftArm;
        float walk = Mth.cos(limbSwing * 0.6662F + (side == HumanoidArm.RIGHT ? Mth.PI : 0.0F))
                * limbSwingAmount / flightScale;
        if (((HumanoidModel<?>) (Object) this).riding) {
            walk -= Mth.PI / 5.0F;
        }
        arm.xRot = walk * 0.5F - Mth.PI / 10.0F;
        arm.yRot = 0.0F;
        arm.zRot = 0.0F;
    }

    @Inject(method = "setupAttackAnimation", at = @At("HEAD"), cancellable = true)
    private void killgansword$skipTickSwing(LivingEntity entity, float ageInTicks, CallbackInfo ci) {
        if (entity instanceof Player player) {
            InteractionHand hand = player.swingingArm == null ? InteractionHand.MAIN_HAND : player.swingingArm;
            if (ThirdPersonBlockAnim.holdsEndOfTime(player, hand)) {
                ci.cancel();
            }
        }
    }

    @Inject(method = "setupAnim", at = @At("RETURN"))
    private void killgansword$animateArms(LivingEntity entity, float limbSwing, float limbSwingAmount,
                                          float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (!(entity instanceof Player player)) {
            return;
        }
        this.killgansword$animateArm(player, InteractionHand.MAIN_HAND);
        this.killgansword$animateArm(player, InteractionHand.OFF_HAND);
    }

    @Unique
    private boolean killgansword$otherHandOwnsPose(HumanoidArm side) {
        // Do not replace the supporting arm of a bow/crossbow or another two-handed item.
        return (side == HumanoidArm.RIGHT ? this.leftArmPose : this.rightArmPose).isTwoHanded();
    }

    @Unique
    private void killgansword$animateArm(Player player, InteractionHand hand) {
        if (!ThirdPersonBlockAnim.holdsEndOfTime(player, hand)) {
            return;
        }
        HumanoidArm side = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        HumanoidModel.ArmPose pose = side == HumanoidArm.RIGHT ? this.rightArmPose : this.leftArmPose;
        if ((pose == HumanoidModel.ArmPose.ITEM || pose == HumanoidModel.ArmPose.BLOCK)
                && !this.killgansword$otherHandOwnsPose(side)) {
            ThirdPersonBlockAnim.applyThirdPersonArm(player, hand,
                    side == HumanoidArm.RIGHT ? this.rightArm : this.leftArm, this.head.xRot);
        }
    }
}
