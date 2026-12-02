package wakaba.hiiro.fuckrainmelody.client.eot;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/** Not weather/particles: deterministic cell field, independent real-time clock, depth-tested quads. */
final class EndOfTimeRain {
    private static final Map<Long, Surface> SURFACES = new HashMap<>();
    private static final double CELL = 1.35;
    private static int budget;
    private static Vec3 lastCamera = Vec3.ZERO;
    private record Surface(double y, float expires) {}

    static void reset() {
        SURFACES.clear();
        lastCamera = Vec3.ZERO;
    }

    static void draw(PoseStack pose, Camera camera, Matrix4f projection) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        Vec3 cam = camera.getPosition();
        if (cam.distanceToSqr(lastCamera) > 80 * 80 || SURFACES.size() > 4096) SURFACES.clear();
        lastCamera = cam;
        budget = 32;
        float time = EndOfTimeClient.effectTime();
        float amount = Mth.clamp(EndOfTimeClient.rainAmount(), 0, 1);
        EndOfTimeVisuals.worldState();
        var shader = EndOfTimeShaders.rain;
        shader.safeGetUniform("ViewMat").set(pose.last().pose());
        shader.safeGetUniform("Projection").set(projection);
        shader.safeGetUniform("Time").set(time);
        shader.safeGetUniform("Amount").set(amount);
        RenderSystem.setShader(() -> shader);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        int cx = Mth.floor(cam.x / CELL), cz = Mth.floor(cam.z / CELL);
        // Rotate cache visitation priority, so expired cells cannot starve fresh cells.
        int order = Mth.floor(time * 29) & 31;
        for (int ring = 0; ring <= 19; ring++) {
            for (int ox = -ring; ox <= ring; ox++) {
                for (int oz = -ring; oz <= ring; oz++) {
                    if (Math.max(Math.abs(ox), Math.abs(oz)) != ring) continue;
                    int gx = cx + ox, gz = cz + oz;
                    long seed = mix(((long) gx << 32) ^ (gz & 0xFFFFFFFFL));
                    double x = (gx + 0.14 + unit(seed) * 0.72) * CELL;
                    double z = (gz + 0.14 + unit(seed >>> 17) * 0.72) * CELL;
                    double dx = x - cam.x, dz = z - cam.z;
                    double dist = Math.sqrt(dx * dx + dz * dz);
                    if (dist > 25.0) continue;
                    double floor = surface(level, x, z, time, ((gx + gz + order) & 7) == 0);
                    if (!Double.isFinite(floor)) continue;
                    float phase = unit(seed >>> 9);
                    // Absolute 32m lattice: camera movement never drags rain along with it.
                    double fall = time * (11.0 + unit(seed >>> 31) * 8.0) + phase * 32;
                    double band = Math.floor((cam.y + fall) / 32.0) * 32.0 - fall;
                    for (int k = -1; k <= 1; k++) {
                        double bottom = band + k * 32;
                        double length = 1.1 + unit(seed >>> 23) * 2.6;
                        double top = bottom + length;
                        if (top < floor || bottom > cam.y + 21 || top < cam.y - 19) continue;
                        bottom = Math.max(bottom, floor + 0.025);
                        if (top - bottom < 0.04) continue;
                        double inv = 1.0 / Math.max(0.01, dist);
                        // Camera-facing world-space strip. A tiny slant changes with cell seed.
                        double wx = dz * inv * 0.025, wz = -dx * inv * 0.025;
                        double lean = (phase - 0.5) * 0.17;
                        float opacity = (float) Math.pow(Math.max(0, 1 - dist / 25), 0.8);
                        int a = Mth.clamp((int) (opacity * 225), 0, 255);
                        int hue = (int) (phase * 255);
                        vertex(b, dx - wx, bottom - cam.y, dz - wz, 0, 0, hue, a);
                        vertex(b, dx + wx, bottom - cam.y, dz + wz, 1, 0, hue, a);
                        vertex(b, dx + wx + lean, top - cam.y, dz + wz, 1, 1, hue, a);
                        vertex(b, dx - wx + lean, top - cam.y, dz - wz, 0, 1, hue, a);
                    }
                }
            }
        }
        BufferUploader.drawWithShader(b.end());
    }

    private static double surface(ClientLevel level, double x, double z, float time, boolean refresh) {
        int bx = Mth.floor(x), bz = Mth.floor(z);
        long key = BlockPos.asLong(bx, 0, bz);
        Surface old = SURFACES.get(key);
        if (old != null && (time < old.expires || budget == 0 || !refresh)) return old.y;
        if (budget == 0 || !level.hasChunk(bx >> 4, bz >> 4)) return old == null ? Double.NaN : old.y;
        budget--;
        int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
        Vec3 start = new Vec3(x, h + 1, z), end = new Vec3(x, h - 3, z);
        HitResult hit = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, Minecraft.getInstance().getCameraEntity()));
        double y = hit.getType() == HitResult.Type.MISS ? h : hit.getLocation().y;
        SURFACES.put(key, new Surface(y, time + 0.65F + unit(mix(key)) * 0.4F));
        return y;
    }

    private static void vertex(BufferBuilder b, double x, double y, double z, float u, float v, int hue, int a) {
        b.vertex(x, y, z).uv(u, v).color(hue, 255, 255, a).endVertex();
    }

    static long mix(long n) {
        n = (n ^ (n >>> 30)) * 0xBF58476D1CE4E5B9L;
        n = (n ^ (n >>> 27)) * 0x94D049BB133111EBL;
        return n ^ (n >>> 31);
    }

    static float unit(long n) {
        return (n & 0xFFFFFFL) / 16777216.0F;
    }
}
