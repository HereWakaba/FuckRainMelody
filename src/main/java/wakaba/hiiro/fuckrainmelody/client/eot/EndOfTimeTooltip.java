package wakaba.hiiro.fuckrainmelody.client.eot;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector2ic;

import java.util.ArrayList;
import java.util.List;

public final class EndOfTimeTooltip {
    private EndOfTimeTooltip() {}

    public static void render(GuiGraphics graphics, Font font, List<ClientTooltipComponent> original,
                              int mouseX, int mouseY, ClientTooltipPositioner positioner) {
        if (original.isEmpty()) return;
        int maxWidth = Math.max(16, graphics.guiWidth() - 20);
        List<ClientTooltipComponent> lines = new ArrayList<>();
        for (ClientTooltipComponent line : original) {
            if (line instanceof ClientTextTooltip text) {
                // Re-measure with the dedicated atlas and wrap preserving every codepoint/style.
                var component = EndOfTimeText.tooltipComponent(text.text);
                for (var wrapped : font.split(component, maxWidth)) lines.add(ClientTooltipComponent.create(wrapped));
            } else {
                // Custom mod images/data are not discarded or converted to strings.
                lines.add(line);
            }
        }
        int width = 0, height = lines.size() == 1 ? -2 : 0;
        for (var line : lines) { width = Math.max(width, line.getWidth(font)); height += line.getHeight(); }
        Vector2ic preferred = positioner.positionTooltip(graphics.guiWidth(), graphics.guiHeight(), mouseX, mouseY, width, height);
        int x = Mth.clamp(preferred.x(), 8, Math.max(8, graphics.guiWidth() - width - 8));
        int y = Mth.clamp(preferred.y(), 8, Math.max(8, graphics.guiHeight() - height - 8));
        // Very tall/custom image tooltips are uniformly fitted, rather than silently dropping lines.
        float fit = Math.min(1.0F, Math.min((graphics.guiWidth() - 16.0F) / Math.max(1, width),
                (graphics.guiHeight() - 16.0F) / Math.max(1, height)));
        if (fit < 1) { x = 8; y = 8; }
        graphics.pose().pushPose();
        EndOfTimeText.pushTooltip();
        try (EndOfTimeRenderState ignored = new EndOfTimeRenderState()) {
            graphics.flush();
            graphics.pose().translate(x + Math.sin(EndOfTimeText.time() * 17.0) * 0.3,
                    y + Math.sin(EndOfTimeText.time() * 21.0) * 0.25, 400);
            graphics.pose().scale(fit, fit, 1);
            background(graphics, width, height);
            graphics.pose().translate(0, 0, 1);
            int lineY = 0;
            for (int i = 0; i < lines.size(); i++) {
                var line = lines.get(i);
                line.renderText(font, 0, lineY, graphics.pose().last().pose(), graphics.bufferSource());
                lineY += line.getHeight() + (i == 0 ? 2 : 0);
            }
            graphics.flush();
            lineY = 0;
            for (int i = 0; i < lines.size(); i++) {
                var line = lines.get(i);
                // Integer layout is stable; glyph-level jitter comes from StringRenderOutput.
                line.renderImage(font, 0, lineY, graphics);
                lineY += line.getHeight() + (i == 0 ? 2 : 0);
            }
            graphics.flush();
        } finally {
            EndOfTimeText.popTooltip();
            graphics.pose().popPose();
        }
    }

    private static void background(GuiGraphics graphics, int width, int height) {
        if (EndOfTimeShaders.tooltip == null) return;
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        var shader = EndOfTimeShaders.tooltip;
        shader.safeGetUniform("Time").set(EndOfTimeText.time());
        shader.safeGetUniform("PanelSize").set(width + 10.0F, height + 10.0F);
        RenderSystem.setShader(() -> shader);
        Matrix4f m = graphics.pose().last().pose();
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        b.vertex(m, -5, -5, 0).uv(0, 0).color(255, 255, 255, 255).endVertex();
        b.vertex(m, width + 5, -5, 0).uv(1, 0).color(255, 255, 255, 255).endVertex();
        b.vertex(m, width + 5, height + 5, 0).uv(1, 1).color(255, 255, 255, 255).endVertex();
        b.vertex(m, -5, height + 5, 0).uv(0, 1).color(255, 255, 255, 255).endVertex();
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
    }
}
