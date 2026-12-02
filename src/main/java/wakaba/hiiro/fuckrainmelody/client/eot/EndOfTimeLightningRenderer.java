package wakaba.hiiro.fuckrainmelody.client.eot;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import wakaba.hiiro.fuckrainmelody.eot.EndOfTimeLightning;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Each entity has its own seeded tree and age; all trees share one registered core shader. */
public final class EndOfTimeLightningRenderer extends EntityRenderer<EndOfTimeLightning> {
    private record Segment(Vec3 a, Vec3 b, float width, float phase) {}
    private record Tree(float height, List<Segment> segments) {}
    private record Draw(EndOfTimeLightning entity, Matrix4f pose, float age) {}
    private static final Map<EndOfTimeLightning, Tree> TREES = new WeakHashMap<>();
    private static final List<Draw> FRAME = new ArrayList<>();

    public EndOfTimeLightningRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0;
    }

    static void beginFrame() { FRAME.clear(); }
    static void reset() { FRAME.clear(); TREES.clear(); }

    @Override
    public boolean shouldRender(EndOfTimeLightning entity, Frustum frustum, double x, double y, double z) {
        double h = Math.max(24, entity.height());
        // Branch drift is at most 0.225*h, plus trunk spread, ribbon width and jitter.
        double r = h * 0.30 + 4;
        AABB box = new AABB(entity.getX() - r, entity.getY() - 2, entity.getZ() - r,
                entity.getX() + r, entity.getY() + h + 2, entity.getZ() + r);
        // Do not delegate the entity's tiny base-BB distance test: the upper bolt may be visible.
        double distance = box.distanceToSqr(new Vec3(x, y, z));
        double limit = Math.max(128, Minecraft.getInstance().options.getEffectiveRenderDistance() * 16.0 + r);
        return distance < limit * limit && (entity.noCulling || frustum.isVisible(box));
    }

    @Override
    public void render(EndOfTimeLightning entity, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        if (EndOfTimeShaders.lightning == null) return;
        FRAME.add(new Draw(entity, new Matrix4f(pose.last().pose()), entity.visualAge(partialTick)));
        // Deliberately no super.render: no vanilla lightning, name-tag event, fire or white flash.
    }

    @Override
    public ResourceLocation getTextureLocation(EndOfTimeLightning entity) {
        return EndOfTimeShaders.id("textures/font/endoftime.png"); // Shader is entirely procedural.
    }

    static void draw(Matrix4f projection) {
        if (EndOfTimeShaders.lightning == null) { FRAME.clear(); return; }
        EndOfTimeVisuals.worldState();
        var shader = EndOfTimeShaders.lightning;
        shader.safeGetUniform("Projection").set(projection);
        shader.safeGetUniform("Time").set(EndOfTimeClient.effectTime());
        RenderSystem.setShader(() -> shader);
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        for (Draw draw : FRAME) {
            EndOfTimeLightning entity = draw.entity;
            float h = Math.max(24, entity.height());
            Tree tree = TREES.get(entity);
            if (tree == null || tree.height != h) {
                tree = build(entity.seed(), h);
                TREES.put(entity, tree);
            }
            float age = Math.max(0, draw.age);
            float fade = Mth.clamp(age / 0.045F, 0, 1) * (1 - Mth.clamp((age - 0.52F) / 0.38F, 0, 1));
            if (fade <= 0) continue;
            shader.safeGetUniform("ViewMat").set(new Matrix4f());
            shader.safeGetUniform("Seed").set(EndOfTimeRain.unit(EndOfTimeRain.mix(entity.seed())) * 4096.0F);
            shader.safeGetUniform("Age").set(age);
            shader.safeGetUniform("Opacity").set(fade);
            BufferBuilder b = Tesselator.getInstance().getBuilder();
            b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            Vec3 viewer = camera.subtract(entity.position());
            for (Segment segment : tree.segments) {
                Vec3 a = animate(segment.a, h, age, segment.phase);
                Vec3 end = animate(segment.b, h, age, segment.phase);
                Vec3 direction = end.subtract(a);
                Vec3 toward = viewer.subtract(a.add(end).scale(0.5));
                Vec3 side = direction.cross(toward);
                if (side.lengthSqr() < 1.0E-8) side = new Vec3(1, 0, 0);
                side = side.normalize().scale(segment.width);
                // Broad ribbon includes feathered halo; narrow star-lit core is procedural.
                emit(b, draw.pose, a.subtract(side), 0, (float) (a.y / h), segment.phase);
                emit(b, draw.pose, a.add(side), 1, (float) (a.y / h), segment.phase);
                emit(b, draw.pose, end.add(side), 1, (float) (end.y / h), segment.phase);
                emit(b, draw.pose, end.subtract(side), 0, (float) (end.y / h), segment.phase);
            }
            BufferUploader.drawWithShader(b.end());
        }
        FRAME.clear();
    }

    private static Vec3 animate(Vec3 v, float h, float age, float phase) {
        double envelope = Math.sin(Math.PI * Mth.clamp((float) (v.y / h), 0, 1));
        double jitter = Math.sin(age * 54 + phase * 19 + v.y * 0.53) * 0.15 * envelope;
        return v.add(jitter, 0, jitter * 0.7);
    }

    private static Tree build(long seed, float h) {
        RandomSource random = RandomSource.create(seed);
        List<Segment> segments = new ArrayList<>();
        int count = Math.max(18, Math.min(96, Mth.ceil(h / 2)));
        Vec3 previous = Vec3.ZERO;
        float width = Mth.clamp(h * 0.009F, 0.32F, 1.4F);
        for (int i = 1; i <= count; i++) {
            double t = i / (double) count;
            double spread = Math.sin(Math.PI * t) * Math.min(5.5, h * 0.075);
            Vec3 next = new Vec3((random.nextFloat() - 0.5) * spread, t * h, (random.nextFloat() - 0.5) * spread);
            float phase = random.nextFloat();
            segments.add(new Segment(previous, next, width, phase));
            if (i > 3 && i < count - 2 && random.nextFloat() < 0.25) {
                Vec3 branch = previous;
                double bx = (random.nextBoolean() ? 1 : -1) * (1 + random.nextDouble() * 2);
                double bz = (random.nextFloat() - 0.5) * 3;
                int parts = 3 + random.nextInt(4);
                for (int j = 1; j <= parts; j++) {
                    Vec3 tip = previous.add(bx * j * h / 80, -j * h / (count * 1.6), bz * j * h / 100);
                    if (tip.y < 0) break;
                    segments.add(new Segment(branch, tip, width * (0.65F - j * 0.06F), phase));
                    branch = tip;
                }
            }
            previous = next;
        }
        return new Tree(h, List.copyOf(segments));
    }

    private static void emit(BufferBuilder b, Matrix4f pose, Vec3 v, float u, float along, float phase) {
        b.vertex(pose, (float) v.x, (float) v.y, (float) v.z).uv(u, along)
                .color((int) (phase * 255), 255, 255, 255).endVertex();
    }
}
