package wakaba.hiiro.fuckrainmelody.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeCarry;

@Mixin(PlayerRenderer.class)
public abstract class PlayerFirstPersonArmMixin {
    @Inject(method = {"renderRightHand", "renderLeftHand"}, at = @At("HEAD"), cancellable = true)
    private void endoftime$arms(CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.getCameraType().isFirstPerson() && mc.player != null && EndOfTimeCarry.hidesArms(mc.player)) ci.cancel();
    }
}
