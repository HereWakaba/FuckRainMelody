package wakaba.hiiro.fuckrainmelody.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeView;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererStableSkyMixin {
    @Unique private final Matrix4f endoftime$previousProjection = new Matrix4f();
    @Unique private VertexSorting endoftime$previousSorting;

    @Inject(method = {"renderSky", "renderClouds"}, at = @At("HEAD"))
    private void endoftime$skyProjection(CallbackInfo ci) {
        endoftime$previousProjection.set(RenderSystem.getProjectionMatrix());
        endoftime$previousSorting = RenderSystem.getVertexSorting();
        RenderSystem.setProjectionMatrix(EndOfTimeView.skyProjection(endoftime$previousProjection), endoftime$previousSorting);
    }

    @ModifyVariable(method = {"renderSky", "renderClouds"}, at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Matrix4f endoftime$skyArgument(Matrix4f projection) {
        return EndOfTimeView.skyProjection(projection);
    }

    @Inject(method = {"renderSky", "renderClouds"}, at = @At("RETURN"))
    private void endoftime$restoreProjection(CallbackInfo ci) {
        RenderSystem.setProjectionMatrix(endoftime$previousProjection, endoftime$previousSorting);
    }
}
