package wakaba.hiiro.fuckrainmelody.client.eot;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import wakaba.hiiro.fuckrainmelody.init.ModInit;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public final class EndOfTimeCarry {
    private static final double DURATION = 0.56;
    private static final Map<Integer, UUID> AVAILABLE = new LinkedHashMap<>();
    private static final Map<Player, State> STATES = new WeakHashMap<>();
    private static ClientLevel level;

    public static final class State {
        public boolean available;
        public InteractionHand hand;
        public InteractionHand sourceHand;
        public float progress = 1;
        private HumanoidArm backSide;
        private long lastNs;
        private Vec3 position;
        private ItemStack stored = ItemStack.EMPTY;
        private boolean motion;
        private boolean pickup;
        private boolean observedOwned;
        private long pickupUntil;
        private Matrix4f sourceWorld;
        private Matrix4f sourceEye;
        private Matrix4f lastWorld;
        private Matrix4f lastEye;

        public boolean drawing(InteractionHand hand) { return available && motion && this.hand == hand; }
        public boolean returning() { return available && motion && hand == null; }
        public float blend() { return ease(progress); }
    }

    private EndOfTimeCarry() {}

    public static void acceptAvailability(int entityId, boolean available) {
        checkLevel();
        if (available) {
            Player player = level != null && level.getEntity(entityId) instanceof Player p ? p : null;
            AVAILABLE.put(entityId, player == null ? null : player.getUUID());
            while (AVAILABLE.size() > 512) AVAILABLE.remove(AVAILABLE.keySet().iterator().next());
        } else {
            AVAILABLE.remove(entityId);
        }
    }

    public static void reset() {
        AVAILABLE.clear();
        STATES.clear();
        level = Minecraft.getInstance().level;
    }

    public static void reload() { STATES.clear(); }
    private static void checkLevel() { if (level != Minecraft.getInstance().level) reset(); }
    public static boolean isSword(ItemStack stack) { return EndOfTimeSword.isSword(stack); }
    public static HumanoidArm arm(Player player, InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
    }

    private static InteractionHand held(Player player) {
        return isSword(player.getMainHandItem()) ? InteractionHand.MAIN_HAND
                : isSword(player.getOffhandItem()) ? InteractionHand.OFF_HAND : null;
    }

    private static ItemStack inventorySword(Player player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); ++i) {
            ItemStack stack = player.getInventory().getItem(i);
            if (isSword(stack)) return stack;
        }
        return ItemStack.EMPTY;
    }

    private static void retarget(State state, InteractionHand target) {
        state.sourceHand = state.hand;
        state.sourceWorld = state.lastWorld == null ? state.sourceWorld : new Matrix4f(state.lastWorld);
        state.sourceEye = state.lastEye == null ? null : new Matrix4f(state.lastEye);
        state.hand = target;
        state.progress = 0;
        state.motion = true;
        state.lastEye = null;
    }

    public static State get(Player player) {
        checkLevel();
        InteractionHand held = held(player);
        ItemStack inventory = player == Minecraft.getInstance().player ? inventorySword(player) : ItemStack.EMPTY;
        boolean owns = held != null || !inventory.isEmpty();
        if (player != Minecraft.getInstance().player && AVAILABLE.containsKey(player.getId())) {
            UUID identity = AVAILABLE.get(player.getId());
            if (identity == null) AVAILABLE.put(player.getId(), player.getUUID());
            else if (!identity.equals(player.getUUID())) AVAILABLE.remove(player.getId());
            owns |= AVAILABLE.containsKey(player.getId());
        }
        State state = STATES.get(player);
        long now = System.nanoTime();
        if (state == null || state.position != null && state.position.distanceToSqr(player.position()) > 64) {
            state = new State();
            state.hand = held;
            state.backSide = held == null ? player.getMainArm() : arm(player, held);
            state.observedOwned = owns;
            STATES.put(player, state);
            EndOfTimeTrails.clear(player);
        }
        double dt = state.lastNs == 0 ? 0 : (now - state.lastNs) / 1.0e9;
        if (dt > 0.5) dt = 0;
        state.lastNs = now;
        state.position = player.position();
        boolean pending = !state.observedOwned && state.pickup && now <= state.pickupUntil;
        if (owns) state.observedOwned = true;
        state.available = owns || pending;
        if (!state.available) {
            state.hand = null;
            state.motion = state.pickup = false;
            state.stored = ItemStack.EMPTY;
            state.lastWorld = state.lastEye = null;
            return state;
        }
        if (held != state.hand) {
            if (state.hand != null) state.backSide = arm(player, state.hand);
            retarget(state, held);
            EndOfTimeTrails.clear(player);
        } else if (state.motion && (!state.pickup || state.observedOwned)
                && !Minecraft.getInstance().isPaused() && EndOfTimeClient.canTick(player)) {
            state.progress = Math.min(1, state.progress + (float) (Math.max(0, dt) / DURATION));
            if (state.progress >= 1) {
                state.motion = state.pickup = false;
                state.sourceWorld = state.sourceEye = null;
                if (state.hand == null) state.lastWorld = state.lastEye = null;
            }
        }
        if (held != null) {
            ItemStack stack = player.getItemInHand(held);
            if (!ItemStack.matches(state.stored, stack)) state.stored = stack.copy();
            state.backSide = arm(player, held);
        } else if (!inventory.isEmpty() && !ItemStack.matches(state.stored, inventory)) state.stored = inventory.copy();
        else if (state.stored.isEmpty()) state.stored = new ItemStack(ModInit.ENDOFTIME_ITEM.get());
        return state;
    }

    public static void pickup(Player player, ItemStack stack, Matrix4f worldPose) {
        checkLevel();
        State existing = STATES.get(player);
        if (existing != null && existing.available && !existing.stored.isEmpty()) return;
        State state = new State();
        state.available = state.motion = state.pickup = true;
        state.hand = held(player);
        state.backSide = state.hand == null ? player.getMainArm() : arm(player, state.hand);
        state.stored = stack.copy();
        state.stored.setCount(1);
        state.sourceWorld = new Matrix4f(worldPose);
        state.lastWorld = new Matrix4f(worldPose);
        state.progress = 0;
        state.lastNs = System.nanoTime();
        state.pickupUntil = state.lastNs + 1_000_000_000L;
        state.position = player.position();
        STATES.put(player, state);
        EndOfTimeTrails.clear(player);
    }

    public static boolean hidesArms(Player player) {
        State state = get(player);
        return held(player) != null || state.available && state.motion;
    }

    public static ItemStack backStack(Player player) {
        State state = get(player);
        return state.available && state.hand == null ? state.stored : ItemStack.EMPTY;
    }

    public static HumanoidArm backSide(Player player) { return get(player).backSide; }

    public static Matrix4f backMatrix(HumanoidModel<?> model, HumanoidArm side) {
        PoseStack back = new PoseStack();
        model.body.translateAndRotate(back);
        back.translate(side == HumanoidArm.RIGHT ? -0.10 : 0.10, 0.42, 0.43);
        if (side == HumanoidArm.RIGHT) {
            back.mulPose(Axis.YP.rotationDegrees(180));
            back.mulPose(Axis.ZP.rotationDegrees(90));
        }
        back.scale(1.15F, 1.15F, 1.15F);
        return new Matrix4f(back.last().pose());
    }

    private static Matrix4f handMatrix(HumanoidModel<?> model, HumanoidArm side, BakedModel baked) {
        PoseStack hand = new PoseStack();
        model.translateToHand(side, hand);
        hand.mulPose(Axis.XP.rotationDegrees(-90));
        hand.mulPose(Axis.YP.rotationDegrees(180));
        boolean left = side == HumanoidArm.LEFT;
        hand.translate((left ? -1 : 1) / 16.0, 0.125, -0.625);
        baked.getTransforms().getTransform(left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND).apply(left, hand);
        return new Matrix4f(hand.last().pose());
    }

    public static Matrix4f drawMatrix(AbstractClientPlayer player, HumanoidModel<?> model,
                                      ItemStack stack, InteractionHand target, PoseStack root) {
        State state = get(player);
        HumanoidArm side = target == null ? state.backSide : arm(player, target);
        BakedModel baked = Minecraft.getInstance().getItemRenderer().getModel(stack, player.level(), player, player.getId());
        Matrix4f to = target == null ? backMatrix(model, side) : handMatrix(model, side, baked);
        if (!EndOfTimeView.inWorld()) return to;
        Matrix4f from = state.sourceWorld != null
                ? EndOfTimeView.toWorld(root.last().pose()).invert().mul(state.sourceWorld)
                : state.sourceHand != null ? handMatrix(model, arm(player, state.sourceHand), baked) : backMatrix(model, side);
        if (target != null && state.sourceHand != null && state.sourceHand != target && !state.pickup)
            return transfer(from, to, state.progress, side, arm(player, state.sourceHand), false);
        return route(from, to, state.progress, side, false, target == null, state.pickup);
    }

    private static float ease(float t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    private static Matrix4f waypoint(Matrix4f orientation, float x, float y, float z) {
        Matrix4f result = new Matrix4f(orientation);
        result.setTranslation(x, y, z);
        return result;
    }

    public static Matrix4f route(Matrix4f from, Matrix4f to, float progress, HumanoidArm side,
                                 boolean first, boolean reverse, boolean pickup) {
        if (progress <= 0) return new Matrix4f(from);
        if (progress >= 1) return new Matrix4f(to);
        float sign = side == HumanoidArm.RIGHT ? 1 : -1;
        float x = (first ? sign : -sign) * 1.35F;
        float y = first ? -0.75F : 0.45F;
        float rear = first ? 0.35F : 0.45F;
        float front = first ? -0.80F : -0.75F;
        float t = progress;
        Matrix4f start = from;
        if (pickup) {
            float low = first ? Math.min(-1.2F, from.m31()) : Math.max(1.2F, from.m31());
            Matrix4f lifted = waypoint(from, x, low, Math.min(from.m32(), front));
            if (t < 0.18F) return interpolate(from, lifted, ease(t / 0.18F));
            start = lifted;
            t = (t - 0.18F) / 0.82F;
        }
        Matrix4f a;
        Matrix4f b;
        if (reverse) {
            a = waypoint(start, x, y, front);
            b = waypoint(to, x, y, rear);
        } else {
            Quaternionf rotation = start.getUnnormalizedRotation(new Quaternionf()).normalize();
            if (side == HumanoidArm.LEFT) rotation = new Quaternionf().rotationZ(first ? -(float) Math.PI / 2 : (float) Math.PI / 2).mul(rotation);
            a = new Matrix4f().translationRotateScale(new Vector3f(x, y, rear), rotation, start.getScale(new Vector3f()));
            b = waypoint(to, x, y, front);
        }
        if (t < 0.25F) return interpolate(start, a, ease(t / 0.25F));
        if (t < 0.75F) return interpolate(a, b, ease((t - 0.25F) / 0.50F));
        return interpolate(b, to, ease((t - 0.75F) / 0.25F));
    }

    public static Matrix4f transfer(Matrix4f from, Matrix4f to, float progress, HumanoidArm targetSide,
                                    HumanoidArm sourceSide, boolean first) {
        if (progress <= 0) return new Matrix4f(from);
        if (progress >= 1) return new Matrix4f(to);
        float sign = targetSide == HumanoidArm.RIGHT ? 1 : -1;
        float x = (first ? sign : -sign) * 1.35F;
        float y = first ? -1.2F : 1.2F;
        Matrix4f clear = waypoint(from, from.m30(), y, -1.25F);
        Matrix4f a = waypoint(from, x, y, -1.25F);
        Quaternionf rotation = a.getUnnormalizedRotation(new Quaternionf()).normalize();
        if (sourceSide == HumanoidArm.LEFT)
            rotation = new Quaternionf().rotationZ(first ? -(float) Math.PI / 2 : (float) Math.PI / 2).mul(rotation);
        Matrix4f b = new Matrix4f().translationRotateScale(new Vector3f(x, first ? -0.75F : 0.6F, -0.8F), rotation, a.getScale(new Vector3f()));
        Matrix4f c = waypoint(to, x, first ? -0.75F : 0.6F, -0.8F);
        if (progress < 0.15F) return interpolate(from, clear, ease(progress / 0.15F));
        if (progress < 0.35F) return interpolate(clear, a, ease((progress - 0.15F) / 0.20F));
        if (progress < 0.55F) return interpolate(a, b, ease((progress - 0.35F) / 0.20F));
        if (progress < 0.75F) return interpolate(b, c, ease((progress - 0.55F) / 0.20F));
        return interpolate(c, to, ease((progress - 0.75F) / 0.25F));
    }

    public static Matrix4f interpolate(Matrix4f from, Matrix4f to, float t) {
        Vector3f position = from.getTranslation(new Vector3f()).lerp(to.getTranslation(new Vector3f()), t);
        Vector3f scale = from.getScale(new Vector3f()).lerp(to.getScale(new Vector3f()), t);
        Quaternionf rotation = from.getUnnormalizedRotation(new Quaternionf()).normalize()
                .slerp(to.getUnnormalizedRotation(new Quaternionf()).normalize(), t);
        return new Matrix4f().translationRotateScale(position, rotation, scale);
    }

    public static void multiply(PoseStack pose, Matrix4f local) {
        pose.mulPoseMatrix(local);
        pose.last().normal().mul(new Matrix3f(local).invert().transpose());
    }

    public static float reach(Player player, InteractionHand hand) {
        State state = get(player);
        return state.drawing(hand) ? (float) Math.sin(Math.PI * state.progress) * 0.45F : 0;
    }

    private static Matrix4f firstBack(HumanoidArm side) {
        float sign = side == HumanoidArm.RIGHT ? 1 : -1;
        Matrix4f result = new Matrix4f().translation(sign * 1.35F, -0.75F, 0.35F);
        if (side == HumanoidArm.RIGHT) result.rotateY(1.45F).rotateZ(-1.15F);
        return result.scale(1.15F);
    }

    private static Matrix4f eyeSource(State state, Matrix4f root, HumanoidArm side) {
        Matrix4f source = state.sourceEye != null ? new Matrix4f(state.sourceEye)
                : state.sourceWorld != null ? EndOfTimeView.toEye(state.sourceWorld) : new Matrix4f(root).mul(firstBack(side));
        return new Matrix4f(root).invert().mul(source);
    }

    public static void firstPerson(PoseStack pose, Player player, InteractionHand hand,
                                   Matrix4f root, ItemStack stack, boolean left) {
        State state = get(player);
        PoseStack target = new PoseStack();
        target.last().pose().set(new Matrix4f(root).invert().mul(pose.last().pose()));
        Minecraft.getInstance().getItemRenderer().getModel(stack, player.level(), player, player.getId())
                .getTransforms().getTransform(left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                        : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND).apply(left, target);
        Matrix4f from = eyeSource(state, root, arm(player, hand));
        Matrix4f local = state.sourceHand != null && state.sourceHand != hand && !state.pickup
                ? transfer(from, target.last().pose(), state.progress, arm(player, hand), arm(player, state.sourceHand), true)
                : route(from, target.last().pose(), state.progress, arm(player, hand), true, false, state.pickup);
        pose.last().pose().set(root);
        pose.last().normal().set(new Matrix3f(root).invert().transpose());
        multiply(pose, local);
    }

    public static void sample(ItemStack stack, ItemDisplayContext display, PoseStack pose) {
        if (!isSword(stack) || !(EndOfTimeTrails.owner() instanceof Player player)) return;
        boolean first = EndOfTimeTrails.firstPerson();
        if (first ? !EndOfTimeView.inHands() : !EndOfTimeView.inWorld()) return;
        State state = STATES.get(player);
        if (state == null || state.hand != null && EndOfTimeTrails.hand() != state.hand) return;
        Matrix4f preCenter = new Matrix4f(pose.last().pose()).translate(0.5F, 0.5F, 0.5F);
        state.lastWorld = EndOfTimeView.toWorld(preCenter);
        state.lastEye = first ? preCenter : null;
    }

    public static void renderFirstPersonReturn(PoseStack root, Player player, MultiBufferSource buffers, int light) {
        State state = get(player);
        if (!state.returning() || state.stored.isEmpty()) return;
        InteractionHand context = state.sourceHand == null ? InteractionHand.MAIN_HAND : state.sourceHand;
        root.pushPose();
        EndOfTimeTrails.begin(player, context, true, true);
        try {
            Matrix4f base = new Matrix4f(root.last().pose());
            Matrix4f local = route(eyeSource(state, base, state.backSide), firstBack(state.backSide), state.progress,
                    state.backSide, true, true, state.pickup);
            multiply(root, local);
            Minecraft.getInstance().gameRenderer.itemInHandRenderer.renderItem(player, state.stored, ItemDisplayContext.NONE,
                    state.backSide == HumanoidArm.LEFT, root, buffers, light);
        } finally {
            EndOfTimeTrails.end();
            root.popPose();
        }
    }
}
