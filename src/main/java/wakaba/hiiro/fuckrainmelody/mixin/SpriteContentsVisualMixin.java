package wakaba.hiiro.fuckrainmelody.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.SpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeSword;

@Mixin(SpriteContents.class)
public abstract class SpriteContentsVisualMixin {
    @Inject(method = "upload", at = @At("HEAD"))
    private void eot$actualFrame(int atlasX, int atlasY, int sourceX, int sourceY, NativeImage[] images, CallbackInfo ci) {
        SpriteContents self = (SpriteContents) (Object) this;
        // Interpolation buffers start at offset 0 but are NOT frame 0 of the original sheet.
        if (images.length > 0 && images[0] == self.byMipLevel[0]) {
            EndOfTimeSword.uploaded(self.name(), sourceX, sourceY, self.width(), self.height(), images[0].getWidth());
        }
    }
}
