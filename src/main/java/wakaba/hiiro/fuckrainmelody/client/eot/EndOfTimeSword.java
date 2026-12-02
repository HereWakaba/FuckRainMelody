package wakaba.hiiro.fuckrainmelody.client.eot;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.Mth;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import wakaba.hiiro.fuckrainmelody.init.ModInit;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** CPU mask/distance preparation only on reload. No per-frame image scan or resource writes. */
public final class EndOfTimeSword extends SimplePreparableReloadListener<EndOfTimeSword.Prepared> {
    private static final ResourceLocation SOURCE = EndOfTimeShaders.id("textures/item/endoftime.png");
    private static final ResourceLocation SPRITE = EndOfTimeShaders.id("item/endoftime");
    private static final ResourceLocation MASK = EndOfTimeShaders.id("eot/generated_sword_distance");
    private static final int PAD = 32;
    private static final RenderType EDGE_TYPE = new EdgeType();
    private static Prepared data;
    private static int uploadedFrame;
    private static boolean collectingWorld;
    private static final List<WorldSword> WORLD = new ArrayList<>();
    private record WorldSword(Matrix4f pose, Matrix4f view, boolean gui, int frame) {}
    private record Side(float x0, float y0, float x1, float y1, float nx, float ny) {}
    public record Prepared(NativeImage image, int size, int tile, int columns, List<List<Side>> sides) {}

    public static boolean isSword(ItemStack stack) {
        return !stack.isEmpty() && ModInit.ENDOFTIME_ITEM.isPresent() && stack.is(ModInit.ENDOFTIME_ITEM.get());
    }

    public static float supportHeight(org.joml.Quaternionf rotation, float scale) {
        Prepared d = data;
        float lowest = Float.POSITIVE_INFINITY;
        org.joml.Vector3f point = new org.joml.Vector3f();
        if (d != null) {
            for (Side side : d.sides.get(Math.floorMod(uploadedFrame, d.sides.size()))) {
                for (float z : new float[]{-0.03125F, 0.03125F}) {
                    rotation.transform(point.set(side.x0 - 0.5F, side.y0 - 0.5F, z));
                    lowest = Math.min(lowest, point.y * scale);
                    rotation.transform(point.set(side.x1 - 0.5F, side.y1 - 0.5F, z));
                    lowest = Math.min(lowest, point.y * scale);
                }
            }
        } else {
            for (float x : new float[]{-0.5F, 0.5F}) for (float y : new float[]{-0.5F, 0.5F})
                for (float z : new float[]{-0.03125F, 0.03125F}) {
                    rotation.transform(point.set(x, y, z));
                    lowest = Math.min(lowest, point.y * scale);
                }
        }
        return -lowest + 0.005F;
    }

    /** SpriteContents.upload gives actual source frame offsets, including first-frame upload. */
    public static void uploaded(ResourceLocation name, int x, int y, int width, int height, int sheetWidth) {
        if (SPRITE.equals(name) && width > 0 && height > 0) {
            uploadedFrame = (y / height) * Math.max(1, sheetWidth / width) + x / width;
        }
    }

    @Override
    public Prepared prepare(ResourceManager resources, ProfilerFiller profiler) {
        NativeImage atlas = null;
        try (InputStream stream = resources.open(SOURCE); NativeImage source = NativeImage.read(stream)) {
            int n = source.getWidth();
            // The supported source is square frames in a vertical strip (512x12800 by default).
            if (n < 16 || n > 1024 || source.getHeight() % n != 0) throw new IllegalArgumentException("EndOfTime texture must be a square-frame vertical strip");
            int frames = source.getHeight() / n;
            int columns = Mth.ceil(Math.sqrt(frames));
            int rows = (frames + columns - 1) / columns;
            int tile = n + PAD * 2;
            atlas = new NativeImage(tile * columns, tile * rows, true);
            List<List<Side>> contours = new ArrayList<>();
            for (int frame = 0; frame < frames; frame++) {
                boolean[] mask = new boolean[tile * tile];
                float[] distance = new float[mask.length];
                Arrays.fill(distance, 10000);
                for (int y = 0; y < n; y++) {
                    for (int x = 0; x < n; x++) {
                        mask[(y + PAD) * tile + x + PAD] = (source.getPixelRGBA(x, frame * n + y) >>> 24) >= 12;
                    }
                }
                for (int y = 1; y < tile - 1; y++) {
                    for (int x = 1; x < tile - 1; x++) {
                        int i = y * tile + x;
                        if (mask[i] != mask[i - 1] || mask[i] != mask[i + 1] || mask[i] != mask[i - tile] || mask[i] != mask[i + tile]) distance[i] = 0;
                    }
                }
                // Two-pass 8-neighbour distance transform, bounded to the padded halo radius.
                for (int y = 1; y < tile; y++) for (int x = 1; x < tile - 1; x++) {
                    int i = y * tile + x;
                    distance[i] = Math.min(distance[i], Math.min(Math.min(distance[i - 1] + 1, distance[i - tile] + 1),
                            Math.min(distance[i - tile - 1] + 1.414214F, distance[i - tile + 1] + 1.414214F)));
                }
                for (int y = tile - 2; y >= 0; y--) for (int x = tile - 2; x > 0; x--) {
                    int i = y * tile + x;
                    distance[i] = Math.min(distance[i], Math.min(Math.min(distance[i + 1] + 1, distance[i + tile] + 1),
                            Math.min(distance[i + tile - 1] + 1.414214F, distance[i + tile + 1] + 1.414214F)));
                }
                int tx = frame % columns * tile, ty = frame / columns * tile;
                for (int y = 0; y < tile; y++) for (int x = 0; x < tile; x++) {
                    int i = y * tile + x;
                    float signed = (distance[i] + 0.5F) * (mask[i] ? -1 : 1);
                    int red = Mth.clamp(Math.round(127.5F + signed * (127.5F / PAD)), 0, 255);
                    int alphaMask = mask[i] ? 255 : 0;
                    atlas.setPixelRGBA(tx + x, ty + y, 0xFF000000 | (alphaMask << 8) | red);
                }
                contours.add(contour(mask, n, tile));
            }
            return new Prepared(atlas, n, tile, columns, List.copyOf(contours));
        } catch (Exception failure) {
            if (atlas != null) atlas.close();
            LogUtils.getLogger().error("Could not build EndOfTime sword outline", failure);
            return null;
        }
    }

    @Override
    public void apply(Prepared prepared, ResourceManager resources, ProfilerFiller profiler) {
        try (EndOfTimeRenderState ignored = new EndOfTimeRenderState()) {
            RenderSystem.activeTexture(0x84C0);
            if (prepared == null) {
                Minecraft.getInstance().getTextureManager().release(MASK);
                data = null;
                return;
            }
            if (prepared.image.getWidth() > RenderSystem.maxSupportedTextureSize() || prepared.image.getHeight() > RenderSystem.maxSupportedTextureSize()) {
                prepared.image.close();
                Minecraft.getInstance().getTextureManager().release(MASK);
                data = null;
                LogUtils.getLogger().error("EndOfTime distance atlas exceeds GPU texture size");
                return;
            }
            DynamicTexture texture = new DynamicTexture(prepared.image);
            texture.setFilter(true, false);
            // TextureManager closes/reclaims the previous dynamic texture on replacement.
            Minecraft.getInstance().getTextureManager().register(MASK, texture);
            data = prepared;
        }
        EndOfTimeVisuals.invalidateTargets();
    }

    public static void render(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers) {
        Prepared d = data;
        if (!isSword(stack) || d == null || EndOfTimeShaders.edge == null) return;
        int frame = Math.floorMod(uploadedFrame, d.sides.size());
        Matrix4f matrix = pose.last().pose();
        boolean gui = context == ItemDisplayContext.GUI;
        if (collectingWorld) {
            WORLD.add(new WorldSword(new Matrix4f(matrix), new Matrix4f(RenderSystem.getModelViewMatrix()), gui, frame));
            return;
        }
        emitGeometry(buffers.getBuffer(EDGE_TYPE), matrix, d, frame, gui);
    }

    private static void emitGeometry(VertexConsumer b, Matrix4f matrix, Prepared d, int frame, boolean gui) {
        float p = PAD / (float) d.size;
        // Independent padded faces extend beyond baked alpha geometry, NOT a scaled rectangle rim.
        face(b, matrix, d, frame, -p, -p, 1 + p, 1 + p, 8.5F / 16 + 0.001F, gui);
        face(b, matrix, d, frame, -p, -p, 1 + p, 1 + p, 7.5F / 16 - 0.001F, gui);
        if (!gui) for (Side side : d.sides.get(frame)) {
            float outset = 1.2F / d.size;
            float x0 = side.x0 + side.nx * outset, x1 = side.x1 + side.nx * outset;
            float y0 = side.y0 + side.ny * outset, y1 = side.y1 + side.ny * outset;
            emit(b, matrix, d, frame, x0, y0, 7.5F / 16 - 0.001F, false, true);
            emit(b, matrix, d, frame, x1, y1, 7.5F / 16 - 0.001F, false, true);
            emit(b, matrix, d, frame, x1, y1, 8.5F / 16 + 0.001F, false, true);
            emit(b, matrix, d, frame, x0, y0, 8.5F / 16 + 0.001F, false, true);
        }
    }

    static void resetWorldFrame() {
        collectingWorld = false;
        WORLD.clear();
    }

    static void beginWorldFrame() {
        WORLD.clear();
        collectingWorld = true;
    }

    /** World/third-person/dropped outlines stay chromatic even when the world is fully monochrome. */
    static void drawWorld(Matrix4f projection) {
        collectingWorld = false;
        Prepared d = data;
        var shader = EndOfTimeShaders.edge;
        if (d == null || shader == null || WORLD.isEmpty()) { WORLD.clear(); return; }
        EndOfTimeVisuals.worldState();
        shader.setSampler("Sampler0", Minecraft.getInstance().getTextureManager().getTexture(MASK).getId());
        uniforms(d);
        try {
            for (WorldSword sword : WORLD) {
                shader.safeGetUniform("ModelViewMat").set(sword.view);
                shader.safeGetUniform("ProjMat").set(projection);
                BufferBuilder b = Tesselator.getInstance().getBuilder();
                b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                emitGeometry(b, sword.pose, d, Math.floorMod(sword.frame, d.sides.size()), sword.gui);
                shader.apply();
                // Do not use drawWithShader: its global matrices would overwrite the captured view.
                try { BufferUploader.draw(b.end()); } finally { shader.clear(); }
            }
        } finally {
            WORLD.clear();
        }
    }

    private static void uniforms(Prepared d) {
        var shader = EndOfTimeShaders.edge;
        shader.safeGetUniform("Time").set(EndOfTimeText.time());
        shader.safeGetUniform("TileSize").set((float) d.tile);
        shader.safeGetUniform("FrameSize").set((float) d.size);
        shader.safeGetUniform("AtlasSize").set((float) d.image.getWidth(), (float) d.image.getHeight());
    }

    private static void face(VertexConsumer b, Matrix4f m, Prepared d, int f, float x0, float y0, float x1, float y1, float z, boolean gui) {
        emit(b, m, d, f, x0, y0, z, gui, false);
        emit(b, m, d, f, x1, y0, z, gui, false);
        emit(b, m, d, f, x1, y1, z, gui, false);
        emit(b, m, d, f, x0, y1, z, gui, false);
    }

    private static void emit(VertexConsumer b, Matrix4f m, Prepared d, int f, float x, float y, float z, boolean gui, boolean side) {
        float u = ((f % d.columns) * d.tile + PAD + x * d.size) / d.image.getWidth();
        float v = ((f / d.columns) * d.tile + PAD + (1 - y) * d.size) / d.image.getHeight();
        b.vertex(m, x, y, z).uv(u, v).color(255, gui ? 255 : 0, side ? 255 : 0, 255).endVertex();
    }

    private static List<Side> contour(boolean[] mask, int n, int stride) {
        List<Side> result = new ArrayList<>();
        // Merge collinear boundary runs; holes and disconnected animated pieces are retained.
        for (int direction = 0; direction < 4; direction++) {
            boolean horizontal = direction < 2;
            int step = switch (direction) { case 0 -> -stride; case 1 -> stride; case 2 -> -1; default -> 1; };
            for (int line = 0; line < n; line++) {
                int run = -1;
                for (int t = 0; t <= n; t++) {
                    int x = horizontal ? t : line, y = horizontal ? line : t;
                    int i = (y + PAD) * stride + x + PAD;
                    boolean boundary = t < n && mask[i] && !mask[i + step];
                    if (boundary && run < 0) run = t;
                    if (!boundary && run >= 0) {
                        float x0, y0, x1, y1, nx = 0, ny = 0;
                        if (horizontal) {
                            x0 = run / (float) n; x1 = t / (float) n;
                            y0 = y1 = 1 - (line + (direction == 1 ? 1 : 0)) / (float) n;
                            ny = direction == 0 ? 1 : -1;
                        } else {
                            x0 = x1 = (line + (direction == 3 ? 1 : 0)) / (float) n;
                            y0 = 1 - run / (float) n; y1 = 1 - t / (float) n;
                            nx = direction == 2 ? -1 : 1;
                        }
                        result.add(new Side(x0, y0, x1, y1, nx, ny));
                        run = -1;
                    }
                }
            }
        }
        return List.copyOf(result);
    }

    private static final class EdgeType extends RenderType {
        private static EndOfTimeRenderState scope;
        EdgeType() {
            super("endoftime_silhouette", DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS,
                    65536, false, true, EdgeType::start, EdgeType::stop);
        }
        private static void start() {
            scope = new EndOfTimeRenderState();
            EndOfTimeVisuals.worldState();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.setShaderTexture(0, MASK);
            var shader = EndOfTimeShaders.edge;
            uniforms(data);
            RenderSystem.setShader(() -> shader);
        }
        private static void stop() {
            if (scope != null) { scope.close(); scope = null; }
        }
    }
}
