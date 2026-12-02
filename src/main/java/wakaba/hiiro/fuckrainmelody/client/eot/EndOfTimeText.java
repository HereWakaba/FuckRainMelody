package wakaba.hiiro.fuckrainmelody.client.eot;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Matrix4f;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/** Same visual-frame time for shadow, glyph, halo and all tooltip lines. Width is never animated. */
public final class EndOfTimeText {
    public static final ResourceLocation FONT = EndOfTimeShaders.id("endoftime");
    private static float frameTime;
    private static int tooltipDepth;
    private static boolean collectingWorld;
    private static final List<Consumer<MultiBufferSource>> WORLD_NAMES = new ArrayList<>();
    private static final BufferBuilder NAME_BUFFER = new BufferBuilder(8192);

    private EndOfTimeText() {}

    public static void beginFrame() {
        frameTime = EndOfTimeClient.effectTime();
        collectingWorld = false;
        WORLD_NAMES.clear();
    }

    static void beginWorldFrame() {
        collectingWorld = true;
        WORLD_NAMES.clear();
    }

    public static void renderGlyph(Font font, BakedGlyph glyph, boolean bold, boolean italic, float boldOffset,
                                   float x, float y, Matrix4f pose, MultiBufferSource source, Font.DisplayMode mode,
                                   float r, float g, float b, float alpha, int light, boolean name) {
        if (name && collectingWorld) {
            Matrix4f captured = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(pose);
            WORLD_NAMES.add(buffers -> font.renderChar(glyph, bold, italic, boldOffset, x, y, captured,
                    buffers.getBuffer(glyph.renderType(mode)), r, g, b, alpha, light));
        } else {
            font.renderChar(glyph, bold, italic, boldOffset, x, y, pose,
                    source.getBuffer(glyph.renderType(mode)), r, g, b, alpha, light);
        }
    }

    public static boolean queueEffect(Font font, BakedGlyph.Effect effect, Matrix4f pose, Font.DisplayMode mode, int light, boolean name) {
        if (!name || !collectingWorld) return false;
        Matrix4f captured = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(pose);
        BakedGlyph white = font.getFontSet(Style.DEFAULT_FONT).whiteGlyph();
        WORLD_NAMES.add(buffers -> white.renderEffect(effect, captured, buffers.getBuffer(white.renderType(mode)), light));
        return true;
    }

    /** Marked 3D text is also chromatic after the world grayscale pass, not just GUI text. */
    static void drawWorld(Matrix4f projection) {
        collectingWorld = false;
        if (WORLD_NAMES.isEmpty()) return;
        Matrix4f previousProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting sorting = RenderSystem.getVertexSorting();
        PoseStack view = RenderSystem.getModelViewStack();
        view.pushPose();
        view.setIdentity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(projection, sorting);
        MultiBufferSource.BufferSource source = MultiBufferSource.immediate(NAME_BUFFER);
        try {
            for (Consumer<MultiBufferSource> glyph : WORLD_NAMES) glyph.accept(source);
            source.endBatch();
        } finally {
            WORLD_NAMES.clear();
            view.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(previousProjection, sorting);
        }
    }
    public static float time() { return frameTime; }
    public static void pushTooltip() { tooltipDepth++; }
    public static void popTooltip() { tooltipDepth = Math.max(0, tooltipDepth - 1); }
    public static boolean tooltip() { return tooltipDepth > 0; }
    public static boolean marked(Style style) { return FONT.equals(style.getFont()); }

    public static int color(int index, int codepoint, boolean name) {
        double phase = frameTime * (name ? 1.8 : 1.1) + index * 0.23 + codepoint * 0.017;
        int r = Mth.clamp((int) (177 + 67 * Math.sin(phase)), 0, 255);
        int g = Mth.clamp((int) (182 + 61 * Math.sin(phase + 2.09)), 0, 255);
        int b = Mth.clamp((int) (208 + 45 * Math.sin(phase + 4.18)), 0, 255);
        return r << 16 | g << 8 | b;
    }

    public static float jitterX(int index) { return (float) Math.sin(frameTime * 20.0 + index * 2.7) * 0.16F; }
    public static float jitterY(int index) { return (float) Math.sin(frameTime * 24.0 + index * 1.8) * 0.20F; }

    public static boolean exactName(String text) {
        return "End of Time".equalsIgnoreCase(text) || "时间终焉".equals(text);
    }

    /** Used only for known EndOfTime items/tooltip lines, never globally matching unrelated text. */
    public static Component mark(Component component) {
        return component.copy().withStyle(style -> style.withFont(FONT));
    }

    public static Component tooltipComponent(FormattedCharSequence sequence) {
        MutableComponent text = Component.empty();
        sequence.accept((index, style, cp) -> {
            text.append(Component.literal(new String(Character.toChars(cp))).withStyle(style.withFont(FONT)));
            return true;
        });
        return text;
    }
}
