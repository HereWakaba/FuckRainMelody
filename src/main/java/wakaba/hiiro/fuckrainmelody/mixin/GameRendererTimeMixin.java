package wakaba.hiiro.fuckrainmelody.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.GameRenderer;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeClient;

@Mixin(GameRenderer.class)
public abstract class GameRendererTimeMixin {
    @Shadow private int tick;

    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void endoftime$frame(float partialTick, long time, PoseStack pose, CallbackInfo ci) {
        EndOfTimeClient.beginFrame(partialTick);
    }

    @Redirect(method = "tick", at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/GameRenderer;tick:I", opcode = Opcodes.PUTFIELD))
    private void endoftime$clock(GameRenderer renderer, int value) {
        if (!EndOfTimeClient.isFrozen()) tick = value;
    }
}
