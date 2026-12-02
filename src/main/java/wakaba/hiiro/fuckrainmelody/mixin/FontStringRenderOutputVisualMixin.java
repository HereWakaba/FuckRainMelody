package wakaba.hiiro.fuckrainmelody.mixin;

import com.mojang.blaze3d.font.GlyphInfo;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.gui.font.glyphs.EmptyGlyph;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Style;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeText;

/** Target the glyph sink rather than one GUI: Component, chat, nametags, books and HUD keep styles. */
@Mixin(Font.StringRenderOutput.class)
public abstract class FontStringRenderOutputVisualMixin {
    @Shadow @Final private Font this$0;
    @Shadow @Final private MultiBufferSource bufferSource;
    @Shadow @Final private boolean dropShadow;
    @Shadow @Final private float a;
    @Shadow @Final private Matrix4f pose;
    @Shadow @Final private Font.DisplayMode mode;
    @Shadow @Final private int packedLightCoords;
    @Shadow private float x;
    @Shadow private float y;
    @Shadow public abstract void addEffect(BakedGlyph.Effect effect);

    @Inject(method = "accept", at = @At("HEAD"), cancellable = true)
    private void eot$glyph(int index, Style style, int codepoint, CallbackInfoReturnable<Boolean> cir) {
        boolean name = EndOfTimeText.marked(style);
        if (!name && !EndOfTimeText.tooltip()) return;
        FontSet set = this$0.getFontSet(style.getFont());
        GlyphInfo info = set.getGlyphInfo(codepoint, this$0.filterFishyGlyphs);
        BakedGlyph glyph = style.isObfuscated() && codepoint != 32 ? set.getRandomGlyph(info) : set.getGlyph(codepoint);
        boolean bold = style.isBold();
        float advance = info.getAdvance(bold);
        int color = EndOfTimeText.color(index, codepoint, name);
        float dim = dropShadow ? 0.28F : 1;
        float r = ((color >> 16) & 255) / 255.0F * dim;
        float g = ((color >> 8) & 255) / 255.0F * dim;
        float b = (color & 255) / 255.0F * dim;
        float dx = EndOfTimeText.jitterX(index), dy = EndOfTimeText.jitterY(index);
        int renderLight = name ? 15728880 : packedLightCoords;
        if (!(glyph instanceof EmptyGlyph)) {
            float shadow = dropShadow ? info.getShadowOffset() : 0;
            float bx = x + shadow + dx, by = y + shadow + dy;
            float boldOffset = bold ? info.getBoldOffset() : 0;
            // Low-alpha displaced copies form a chromatic micro-halo, not a vanilla effect/particle.
            if (!dropShadow) {
                float halo = a * (name ? 0.16F : 0.075F);
                EndOfTimeText.renderGlyph(this$0, glyph, bold, style.isItalic(), boldOffset, bx - 0.7F, by, pose, bufferSource, mode, r, g, b, halo, renderLight, name);
                EndOfTimeText.renderGlyph(this$0, glyph, bold, style.isItalic(), boldOffset, bx + 0.7F, by, pose, bufferSource, mode, r, g, b, halo, renderLight, name);
                EndOfTimeText.renderGlyph(this$0, glyph, bold, style.isItalic(), boldOffset, bx, by - 0.65F, pose, bufferSource, mode, r, g, b, halo, renderLight, name);
                EndOfTimeText.renderGlyph(this$0, glyph, bold, style.isItalic(), boldOffset, bx, by + 0.65F, pose, bufferSource, mode, r, g, b, halo, renderLight, name);
            }
            EndOfTimeText.renderGlyph(this$0, glyph, bold, style.isItalic(), boldOffset, bx, by, pose, bufferSource, mode, r, g, b, a, renderLight, name);
        }
        float shadow = dropShadow ? 1 : 0;
        if (style.isStrikethrough()) {
            BakedGlyph.Effect effect = new BakedGlyph.Effect(x + shadow - 1, y + shadow + 4.5F,
                    x + shadow + advance, y + shadow + 3.5F, 0.01F, r, g, b, a);
            if (!EndOfTimeText.queueEffect(this$0, effect, pose, mode, renderLight, name)) addEffect(effect);
        }
        if (style.isUnderlined()) {
            BakedGlyph.Effect effect = new BakedGlyph.Effect(x + shadow - 1, y + shadow + 9,
                    x + shadow + advance, y + shadow + 8, 0.01F, r, g, b, a);
            if (!EndOfTimeText.queueEffect(this$0, effect, pose, mode, renderLight, name)) addEffect(effect);
        }
        x += advance; // Exactly the font splitter's width, regardless of animation/shadow phase.
        cir.setReturnValue(true);
    }
}
