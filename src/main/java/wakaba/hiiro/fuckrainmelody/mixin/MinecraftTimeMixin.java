package wakaba.hiiro.fuckrainmelody.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeClient;

@Mixin(Minecraft.class)
public abstract class MinecraftTimeMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void endoftime$beforeTick(CallbackInfo ci) {
        EndOfTimeClient.beforeTick();
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void endoftime$afterTick(CallbackInfo ci) {
        EndOfTimeClient.afterTick();
    }

    @Inject(method = {"setLevel", "clearLevel(Lnet/minecraft/client/gui/screens/Screen;)V"}, at = @At("HEAD"))
    private void endoftime$reset(CallbackInfo ci) {
        EndOfTimeClient.reset();
    }
}
