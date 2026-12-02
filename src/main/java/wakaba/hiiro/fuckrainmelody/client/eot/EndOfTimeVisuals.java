package wakaba.hiiro.fuckrainmelody.client.eot;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/** Color-only post process, then chromatic lightning and world-anchored rain, before hands. */
public final class EndOfTimeVisuals {
    private static TextureTarget worldCopy;
    private static boolean targetsDirty;
    private static Object lastLevel;

    private EndOfTimeVisuals() {}

    public static void beginWorldFrame() {
        EndOfTimeLightningRenderer.beginFrame();
        EndOfTimeSword.beginWorldFrame();
        EndOfTimeText.beginWorldFrame();
    }

    public static void beginVisualFrame() {
        EndOfTimeText.beginFrame();
        EndOfTimeSword.resetWorldFrame();
        Object level = Minecraft.getInstance().level;
        if (level != lastLevel) {
            lastLevel = level;
            EndOfTimeRain.reset();
            EndOfTimeLightningRenderer.reset();
            invalidateTargets();
        }
        if (targetsDirty) {
            // Reload can be initiated off-thread; GL destruction belongs here.
            if (worldCopy != null) {
                try (EndOfTimeRenderState ignored = new EndOfTimeRenderState()) {
                    RenderSystem.activeTexture(0x84C0);
                    worldCopy.destroyBuffers();
                }
                worldCopy = null;
            }
            targetsDirty = false;
        }
    }

    public static void invalidateTargets() {
        targetsDirty = true;
    }

    public static void world(PoseStack pose, Camera camera, Matrix4f projection, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float charge = Math.max(0.0F, Math.min(1.0F, EndOfTimeClient.charge()));
        float release = EndOfTimeClient.releaseAge();
        boolean shear = release >= 0.0F && release < 0.28F;
        try (EndOfTimeRenderState ignored = new EndOfTimeRenderState()) {
            RenderSystem.activeTexture(0x84C0);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            if ((charge > 0.0001F || shear) && EndOfTimeShaders.world != null) {
                post(mc.getMainRenderTarget(), charge, release);
            }
            // Collected chromatic layers are drawn AFTER grayscale, including world-held swords.
            EndOfTimeTrails.drawWorld(projection);
            EndOfTimeSword.drawWorld(projection);
            EndOfTimeLightningRenderer.draw(projection);
            if (EndOfTimeClient.rainAmount() > 0.0001F && EndOfTimeShaders.rain != null) {
                EndOfTimeRain.draw(pose, camera, projection);
            }
            EndOfTimeText.drawWorld(projection);
        }
    }

    private static void post(RenderTarget main, float charge, float release) {
        if (worldCopy == null) {
            worldCopy = new TextureTarget(main.width, main.height, false, Minecraft.ON_OSX);
            worldCopy.setFilterMode(GL11.GL_LINEAR);
        } else if (worldCopy.width != main.width || worldCopy.height != main.height) {
            worldCopy.resize(main.width, main.height, Minecraft.ON_OSX);
            worldCopy.setFilterMode(GL11.GL_LINEAR);
        }
        RenderSystem.disableScissor();
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, worldCopy.frameBufferId);
        // Never copy, clear, sample or write depth: terrain occlusion remains in the main target.
        GlStateManager._glBlitFrameBuffer(0, 0, main.width, main.height, 0, 0, main.width, main.height,
                GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
        main.bindWrite(true);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        ShaderInstance shader = EndOfTimeShaders.world;
        shader.setSampler("Scene", worldCopy.getColorTextureId());
        shader.safeGetUniform("Charge").set(charge);
        shader.safeGetUniform("ReleaseAge").set(release);
        shader.safeGetUniform("Time").set(EndOfTimeClient.effectTime());
        shader.safeGetUniform("Resolution").set((float) main.width, (float) main.height);
        RenderSystem.setShader(() -> shader);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        b.vertex(-1, -1, 0).uv(0, 0).color(255, 255, 255, 255).endVertex();
        b.vertex(1, -1, 0).uv(1, 0).color(255, 255, 255, 255).endVertex();
        b.vertex(1, 1, 0).uv(1, 1).color(255, 255, 255, 255).endVertex();
        b.vertex(-1, 1, 0).uv(0, 1).color(255, 255, 255, 255).endVertex();
        BufferUploader.drawWithShader(b.end());
    }

    static void worldState() {
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
    }
}
