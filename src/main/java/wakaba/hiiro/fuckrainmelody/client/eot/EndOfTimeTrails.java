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
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import wakaba.hiiro.fuckrainmelody.Fuckrainmelody;
import wakaba.hiiro.fuckrainmelody.client.ThirdPersonBlockAnim;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;


@Mod.EventBusSubscriber(modid = Fuckrainmelody.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class EndOfTimeTrails {
    private static final double TTL = 0.21;
    private static final double STEP = 1.0 / 120;
    private static final int CAPACITY = 32;
    private static final int MAX_TRAILS = 128;
    private static final Map<Key, History> HISTORIES = new LinkedHashMap<>();
    private static final Map<LivingEntity, Double> SWINGS = new WeakHashMap<>();
    private static final Deque<Context> CONTEXT = new ArrayDeque<>();
    private static final Matrix4f VIEW = new Matrix4f();
    private static final Matrix4f INVERSE_VIEW = new Matrix4f();
    private static final Matrix4f HAND_PROJECTION = new Matrix4f();
    private static ShaderInstance shader;
    private static ClientLevel level;
    private static Object cameraType;
    private static LivingEntity cameraOwner;
    private static Vec3 camera = Vec3.ZERO;
    private static boolean worldReady;
    private static boolean handReady;
    private static long frame;

    private record Context(LivingEntity owner, InteractionHand hand, boolean firstPerson, boolean drawing) {}
    private record Key(UUID uuid, InteractionHand hand, boolean firstPerson) {}
    private record Edge(Vector3d root, Vector3d tip, double time) {}

    private static final class History {
        private final Edge[] ring = new Edge[CAPACITY];
        private int start, count;
        private Edge previous;
        private double nextSample;
        private double activeUntil;
        private boolean blocking;
        private boolean wasActive;
        private ItemStack stack = ItemStack.EMPTY;
        private Vec3 ownerPosition;
        private int entityId;
        private int selectedSlot = -1;
        private long sampledFrame = -1;

        private void append(Edge edge) {
            if (count == CAPACITY) {
                start = (start + 1) % CAPACITY;
                --count;
            }
            ring[(start + count++) % CAPACITY] = edge;
        }

        private Edge edge(int i) { return ring[(start + i) % CAPACITY]; }

        private void prune(double now) {
            while (count > 0 && now - edge(0).time > TTL) {
                ring[start] = null;
                start = (start + 1) % CAPACITY;
                --count;
            }
        }

        private void breakStrip() {
            for (int i = 0; i < CAPACITY; ++i) ring[i] = null;
            start = count = 0;
            previous = null;
        }
    }

    private EndOfTimeTrails() {}

    @SubscribeEvent
    public static void registerShader(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(), EndOfTimeShaders.id("eot_trail"),
                DefaultVertexFormat.POSITION_TEX_COLOR), loaded -> {
            shader = loaded;
            reset();
            EndOfTimeCarry.reload();
        });
    }

    private static double now() { return System.nanoTime() / 1.0e9; }

    public static void reset() {
        HISTORIES.clear();
        SWINGS.clear();
        CONTEXT.clear();
        worldReady = handReady = false;
        level = Minecraft.getInstance().level;
        cameraType = Minecraft.getInstance().options.getCameraType();
        cameraOwner = Minecraft.getInstance().getCameraEntity() instanceof LivingEntity living ? living : null;
    }

    public static void clear(LivingEntity entity) {
        HISTORIES.keySet().removeIf(key -> key.uuid.equals(entity.getUUID()));
        SWINGS.remove(entity);
    }

    private static void checkEnvironment() {
        Minecraft mc = Minecraft.getInstance();
        LivingEntity owner = mc.getCameraEntity() instanceof LivingEntity living ? living : null;
        if (level != mc.level || cameraType != mc.options.getCameraType() || cameraOwner != owner) reset();
    }


    public static void captureWorld(PoseStack view, Camera activeCamera) {
        checkEnvironment();
        if (worldReady && camera.distanceToSqr(activeCamera.getPosition()) > 64) {
            HISTORIES.clear();
            SWINGS.clear();
        }
        VIEW.set(view.last().pose());
        INVERSE_VIEW.set(VIEW).invert();
        camera = activeCamera.getPosition();
        worldReady = true;
        handReady = false;
        CONTEXT.clear();
        ++frame;
        prune(now());
    }


    public static void captureHandProjection() {
        checkEnvironment();
        HAND_PROJECTION.set(RenderSystem.getProjectionMatrix());
        handReady = true;
    }


    public static void begin(LivingEntity owner, InteractionHand hand, boolean firstPerson, boolean drawing) {
        CONTEXT.push(new Context(owner, hand, firstPerson, drawing));
    }

    public static LivingEntity owner() { return CONTEXT.isEmpty() ? null : CONTEXT.peek().owner; }
    public static InteractionHand hand() { return CONTEXT.isEmpty() ? null : CONTEXT.peek().hand; }
    public static boolean firstPerson() { return !CONTEXT.isEmpty() && CONTEXT.peek().firstPerson; }

    public static void end() {
        if (!CONTEXT.isEmpty()) CONTEXT.pop();
    }


    public static void onSwing(LivingEntity owner) {
        if (owner.level().isClientSide) SWINGS.put(owner, now() + 0.45);
    }

    public static void sample(ItemStack stack, ItemDisplayContext display, PoseStack pose) {
        Context context = CONTEXT.peek();
        if (context == null || !EndOfTimeCarry.isSword(stack)) return;
        if (context.firstPerson ? !EndOfTimeView.inHands() : !EndOfTimeView.inWorld()) return;
        if (display == ItemDisplayContext.GUI || display == ItemDisplayContext.GROUND
                || display == ItemDisplayContext.FIXED || display == ItemDisplayContext.HEAD) return;
        if (display == ItemDisplayContext.NONE && !context.drawing) return;
        if (display != ItemDisplayContext.NONE && display.firstPerson() != context.firstPerson) return;
        if (context.firstPerson ? !handReady : !worldReady) return;
        LivingEntity owner = context.owner;

        if (!EndOfTimeCarry.isSword(owner.getItemInHand(context.hand))) {
            clear(owner);
            return;
        }
        double time = now();
        Key key = new Key(owner.getUUID(), context.hand, context.firstPerson);
        History history = HISTORIES.computeIfAbsent(key, ignored -> new History());
        if (history.sampledFrame == frame) return;
        history.sampledFrame = frame;
        history.entityId = owner.getId();
        int selectedSlot = owner == Minecraft.getInstance().player && context.hand == InteractionHand.MAIN_HAND
                ? Minecraft.getInstance().player.getInventory().selected : -1;
        if (history.selectedSlot != selectedSlot) history.breakStrip();
        history.selectedSlot = selectedSlot;
        if (!ItemStack.isSameItemSameTags(history.stack, stack)
                || history.ownerPosition != null && history.ownerPosition.distanceToSqr(owner.position()) > 64) {
            history.breakStrip();
            history.stack = stack.copy();
            history.blocking = owner.isUsingItem() && owner.getUsedItemHand() == context.hand;
        }
        history.ownerPosition = owner.position();
        boolean blocking = owner.isUsingItem() && owner.getUsedItemHand() == context.hand;
        if (blocking != history.blocking) history.activeUntil = time + 0.30;
        history.blocking = blocking;
        boolean actualSwing = owner.swinging && owner.swingingArm == context.hand
                && (owner.getAttackAnim(Minecraft.getInstance().getFrameTime()) > 0
                || SWINGS.getOrDefault(owner, 0.0) > time);
        boolean springMotion = owner instanceof Player player
                && ThirdPersonBlockAnim.get(player).hand(context.hand).trailActive();
        boolean active = context.drawing || actualSwing || springMotion || history.activeUntil > time;

        Matrix4f effective = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(pose.last().pose());
        Vector3f root = effective.transformPosition(new Vector3f(0.38F, 0.38F, 0.5F));
        Vector3f tip = effective.transformPosition(new Vector3f(0.94F, 0.94F, 0.5F));
        Vector3d rootPoint;
        Vector3d tipPoint;
        if (context.firstPerson) {
            rootPoint = new Vector3d(root);
            tipPoint = new Vector3d(tip);
        } else {
            INVERSE_VIEW.transformPosition(root);
            INVERSE_VIEW.transformPosition(tip);
            rootPoint = new Vector3d(camera.x + root.x, camera.y + root.y, camera.z + root.z);
            tipPoint = new Vector3d(camera.x + tip.x, camera.y + tip.y, camera.z + tip.z);
        }
        if (!rootPoint.isFinite() || !tipPoint.isFinite()) return;
        Edge current = new Edge(rootPoint, tipPoint, time);
        Edge previous = history.previous;
        history.prune(time);
        if (active && !history.wasActive && previous != null) {
            history.breakStrip();
            history.nextSample = previous.time + STEP;
        }
        history.wasActive = active;
        if (previous == null || time - previous.time > 0.5
                || previous.tip.distanceSquared(tipPoint) > 16) {
            history.breakStrip();
            if (active) history.append(current);
            history.nextSample = time + STEP;
        } else if (active) {

            if (history.count == 0) {
                history.append(previous);
                history.nextSample = previous.time + STEP;
            }
            if (tipPoint.distanceSquared(previous.tip) + rootPoint.distanceSquared(previous.root) > 1.0e-7) {
                double first = Math.max(history.nextSample, time - TTL);
                double tick = history.nextSample + Math.ceil(Math.max(0, first - history.nextSample) / STEP) * STEP;
                for (; tick <= time; tick += STEP) {
                    float fraction = (float) ((tick - previous.time) / (time - previous.time));
                    history.append(new Edge(new Vector3d(previous.root).lerp(rootPoint, fraction),
                            new Vector3d(previous.tip).lerp(tipPoint, fraction), tick));
                }
                history.nextSample = tick;
            } else history.nextSample = time + STEP;
        } else {

            history.nextSample = time + STEP;
        }
        history.previous = current;
        while (HISTORIES.size() > MAX_TRAILS) HISTORIES.remove(HISTORIES.keySet().iterator().next());
    }

    private static void prune(double time) {
        Iterator<Map.Entry<Key, History>> iterator = HISTORIES.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Key, History> entry = iterator.next();
            History history = entry.getValue();
            var entity = level == null ? null : level.getEntity(history.entityId);
            if (!(entity instanceof LivingEntity owner) || !owner.getUUID().equals(entry.getKey().uuid)
                    || !EndOfTimeCarry.isSword(owner.getItemInHand(entry.getKey().hand))
                    || history.ownerPosition != null && history.ownerPosition.distanceToSqr(owner.position()) > 64) {
                iterator.remove();
                continue;
            }
            history.prune(time);
            if (history.previous == null || time - history.previous.time > 0.5) iterator.remove();
        }
    }


    public static void drawWorld(Matrix4f projection) {
        if (worldReady) draw(false, projection);
    }


    public static void drawFirstPerson() {
        if (handReady) draw(true, HAND_PROJECTION);
        handReady = false;
        CONTEXT.clear();
    }

    private static void draw(boolean firstPerson, Matrix4f projection) {
        checkEnvironment();
        double time = now();
        prune(time);
        if (shader == null || HISTORIES.isEmpty()) return;
        try (EndOfTimeRenderState ignored = new EndOfTimeRenderState()) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableCull();
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.depthMask(false);
            shader.safeGetUniform("ModelViewMat").set(firstPerson ? new Matrix4f() : VIEW);
            shader.safeGetUniform("ProjMat").set(projection);
            shader.safeGetUniform("Time").set((float) (time % 4096));
            BufferBuilder buffer = Tesselator.getInstance().getBuilder();
            buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            for (Map.Entry<Key, History> entry : HISTORIES.entrySet()) {
                if (entry.getKey().firstPerson != firstPerson) continue;
                History history = entry.getValue();
                for (int i = 1; i < history.count; ++i) quad(buffer, history.edge(i - 1), history.edge(i), firstPerson, time);

                if (history.count > 0 && history.previous != null && time - history.previous.time < TTL
                        && history.previous.time > history.edge(history.count - 1).time) {
                    quad(buffer, history.edge(history.count - 1), history.previous, firstPerson, time);
                }
            }
            shader.apply();
            try { BufferUploader.draw(buffer.end()); } finally { shader.clear(); }
        }
    }

    private static void quad(BufferBuilder buffer, Edge a, Edge b, boolean firstPerson, double time) {

        vertex(buffer, a.root, 0, a.time, firstPerson, time);
        vertex(buffer, a.tip, 1, a.time, firstPerson, time);
        vertex(buffer, b.tip, 1, b.time, firstPerson, time);
        vertex(buffer, b.root, 0, b.time, firstPerson, time);
    }

    private static void vertex(BufferBuilder buffer, Vector3d point, float u, double sampleTime,
                               boolean firstPerson, double time) {
        float x = (float) (point.x - (firstPerson ? 0 : camera.x));
        float y = (float) (point.y - (firstPerson ? 0 : camera.y));
        float z = (float) (point.z - (firstPerson ? 0 : camera.z));
        float age = (float) Math.max(0, Math.min(1, (time - sampleTime) / TTL));
        buffer.vertex(x, y, z).uv(u, (float) (sampleTime % 4096))
                .color(255, 255, 255, Math.round(255 * (1 - age) * (1 - age))).endVertex();
    }
}
