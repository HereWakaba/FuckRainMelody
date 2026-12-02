package wakaba.hiiro.fuckrainmelody.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.UseAnim;
import wakaba.hiiro.fuckrainmelody.init.ModInit;

import java.util.WeakHashMap;

/** Shared render-time clock and pose filters for both views; no world-tick animation phase. */
public final class ThirdPersonBlockAnim {
    private static final double MAX_STEP_SECONDS = 1.0D / 120.0D;
    private static final WeakHashMap<Player, State> STATES = new WeakHashMap<>();

    /** Exact critically damped spring, retaining velocity even when its target changes. */
    public static final class Spring {
        public float value;
        private double velocity;

        public void reset(float value) {
            this.value = value;
            this.velocity = 0.0D;
        }

        public void advance(float target, double dt, double frequency) {
            if (dt <= 0.0D) {
                return;
            }
            double offset = this.value - target;
            double c = this.velocity + frequency * offset;
            double decay = Math.exp(-frequency * dt);
            this.value = (float) (target + (offset + c * dt) * decay);
            this.velocity = (this.velocity - frequency * c * dt) * decay;
        }
    }

    public static final class Pose {
        public final Spring x = new Spring();
        public final Spring y = new Spring();
        public final Spring z = new Spring();
        public final Spring pitch = new Spring();
        public final Spring yaw = new Spring();
        public final Spring roll = new Spring();

        private void advance(float x, float y, float z, float pitch, float yaw, float roll,
                             double dt, double frequency) {
            this.x.advance(x, dt, frequency);
            this.y.advance(y, dt, frequency);
            this.z.advance(z, dt, frequency);
            this.pitch.advance(pitch, dt, frequency);
            this.yaw.advance(yaw, dt, frequency);
            this.roll.advance(roll, dt, frequency);
        }
    }

    private static final class ModelPose {
        private final Pose pose = new Pose();
        private double lastTime;
        private boolean initialized;
    }

    public static final class HandState {
        public final Pose attackPose = new Pose();
        public final Pose blockPose = new Pose();
        public final Spring attackEndYaw = new Spring();
        private final Spring block = new Spring();
        private final WeakHashMap<ModelPart, ModelPose> modelPoses = new WeakHashMap<>();
        private boolean blockRequested;
        private boolean swingOverridesBlock;
        private boolean swinging;
        private double swingElapsed;
        private double swingDuration = 0.3D;
        private float phase;

        private HandState() {
            this.attackPose.yaw.reset(45.0F);
            this.attackEndYaw.reset(-45.0F);
        }

        public boolean trailActive() {
            return this.swinging || (this.block.value > 0.002F && this.block.value < 0.998F)
                    || Math.abs(this.attackPose.x.value) > 0.004F
                    || Math.abs(this.attackPose.roll.value) > 0.3F;
        }

        private void requestBlock(boolean requested) {
            if (requested && !this.blockRequested) {
                // A new right click takes priority over an already running left-click swing.
                this.swingOverridesBlock = false;
            }
            this.blockRequested = requested;
        }

        private void startSwing(double duration) {
            // Only restart the clock: never reset any pose or velocity on a repeated attack.
            this.swingElapsed = 0.0D;
            this.swingDuration = duration;
            this.swinging = true;
            this.swingOverridesBlock = this.blockRequested;
        }

        private void advance(double dt, boolean held, boolean autoSpin) {
            if (!held) {
                this.swinging = false;
                this.swingOverridesBlock = false;
                this.modelPoses.clear();
            }
            if (this.swinging) {
                this.swingElapsed += dt;
                if (this.swingElapsed >= this.swingDuration) {
                    this.swinging = false;
                    this.swingOverridesBlock = false;
                }
            }
            float u = this.swinging ? Mth.clamp((float) (this.swingElapsed / this.swingDuration), 0.0F, 1.0F) : 0.0F;
            // Quintic timing removes vanilla sqrt(swing)'s infinite initial angular velocity.
            this.phase = u * u * u * (u * (u * 6.0F - 15.0F) + 10.0F);
            float blockTarget = this.blockRequested && !this.swingOverridesBlock ? 1.0F : 0.0F;
            this.block.advance(blockTarget, dt, blockTarget > this.block.value ? 18.0D : 22.0D);
            float b = this.block.value;
            float attackWeight = 1.0F - b;
            float root = Mth.sqrt(this.phase);
            float arc = Mth.sin(root * Mth.PI) * attackWeight;
            float twist = Mth.sin(this.phase * this.phase * Mth.PI) * attackWeight;
            boolean spin = held && autoSpin && !this.blockRequested;
            this.attackPose.advance(spin ? -0.4F : -0.4F * arc,
                    spin ? 0.8F : 0.2F * Mth.sin(root * Mth.TWO_PI) * attackWeight,
                    spin ? 0.3F : -0.2F * Mth.sin(this.phase * Mth.PI) * attackWeight,
                    spin ? 0.0F : -80.0F * arc,
                    spin ? 65.0F : 45.0F - 20.0F * twist,
                    spin ? -85.0F : -20.0F * arc, dt, 32.0D);
            this.attackEndYaw.advance(spin ? 0.0F : -45.0F, dt, 32.0D);
            this.blockPose.advance(-0.2F * b, 0.08F * b, 0.0F,
                    -80.0F * b, 30.0F * b, 60.0F * b, dt, 36.0D);
        }
    }

    public static final class State {
        private final HandState main = new HandState();
        private final HandState off = new HandState();
        private long lastNs;
        private double timeSeconds;
        private boolean observedSwing;
        private int observedSwingTime;
        private InteractionHand observedSwingHand;

        public HandState hand(InteractionHand hand) {
            return hand == InteractionHand.MAIN_HAND ? this.main : this.off;
        }
    }

    private ThirdPersonBlockAnim() {
    }

    public static boolean holdsEndOfTime(Player player, InteractionHand hand) {
        return player.getItemInHand(hand).is(ModInit.ENDOFTIME_ITEM.get());
    }

    public static State get(Player player) {
        return STATES.computeIfAbsent(player, p -> new State());
    }

    public static void update(Player player) {
        boolean mainHeld = holdsEndOfTime(player, InteractionHand.MAIN_HAND);
        boolean offHeld = holdsEndOfTime(player, InteractionHand.OFF_HAND);
        State state = STATES.get(player);
        if (state == null && !mainHeld && !offHeld) {
            return;
        }
        if (state == null) {
            state = get(player);
        }
        long now = System.nanoTime();
        double elapsed = state.lastNs == 0L ? 0.0D : Math.max(0.0D, (now - state.lastNs) / 1.0E9D);
        state.lastNs = now;
        if (Minecraft.getInstance().isPaused()
                || !wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeClient.canTick(player)) {
            return;
        }
        // Rebase after a hidden view/long stall, without snapping position or losing velocity.
        if (elapsed > 0.5D) {
            elapsed = 0.0D;
        }
        boolean blocking = player.isUsingItem()
                && player.getUseItem().is(ModInit.ENDOFTIME_ITEM.get())
                && player.getUseItem().getUseAnimation() == UseAnim.BLOCK;
        state.main.requestBlock(blocking && mainHeld && player.getUsedItemHand() == InteractionHand.MAIN_HAND);
        state.off.requestBlock(blocking && offHeld && player.getUsedItemHand() == InteractionHand.OFF_HAND);

        InteractionHand swingHand = player.swingingArm == null ? InteractionHand.MAIN_HAND : player.swingingArm;
        // swingTime detects restarts; real time prevents a frozen swinging flag from looping.
        boolean started = player.swinging && (!state.observedSwing
                || swingHand != state.observedSwingHand || player.swingTime < state.observedSwingTime);
        if (started && holdsEndOfTime(player, swingHand)) {
            state.hand(swingHand).startSwing(swingDuration(player));
        }
        state.observedSwing = player.swinging;
        state.observedSwingHand = swingHand;
        state.observedSwingTime = player.swingTime;

        // Sample the moving swing target at small real-time steps even on a low-FPS frame.
        int steps = Math.max(1, (int) Math.ceil(elapsed / MAX_STEP_SECONDS));
        double dt = elapsed / steps;
        for (int i = 0; i < steps; ++i) {
            state.timeSeconds += dt;
            state.main.advance(dt, mainHeld, player.isAutoSpinAttack());
            state.off.advance(dt, offHeld, player.isAutoSpinAttack());
        }
    }

    private static double swingDuration(Player player) {
        int ticks = 6;
        if (MobEffectUtil.hasDigSpeed(player)) {
            ticks -= 1 + MobEffectUtil.getDigSpeedAmplification(player);
        } else if (player.hasEffect(MobEffects.DIG_SLOWDOWN)) {
            ticks += (1 + player.getEffect(MobEffects.DIG_SLOWDOWN).getAmplifier()) * 2;
        }
        return Math.max(1, ticks) * 0.05D;
    }

    /** Filter the complete canonical arm pose, not just an extra block angle after vanilla. */
    public static void applyThirdPersonArm(Player player, InteractionHand hand, ModelPart arm, float headPitch) {
        State state = get(player);
        HandState animation = state.hand(hand);
        ModelPose model = animation.modelPoses.computeIfAbsent(arm, part -> new ModelPose());
        float b = animation.block.value;
        float p = animation.phase;
        float weight = 1.0F - b;
        float eased = 1.0F - p;
        eased = 1.0F - eased * eased * eased * eased;
        float attackX = (Mth.sin(eased * Mth.PI) * 1.2F
                - Mth.sin(p * Mth.PI) * (headPitch - 0.7F) * 0.75F) * weight;
        HumanoidArm side = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        float sign = side == HumanoidArm.RIGHT ? -1.0F : 1.0F;
        float pitch = arm.xRot - 0.62831855F * b - attackX;
        float yaw = arm.yRot + sign * (Mth.PI / 6.0F * b + 0.25F * Mth.sin(p * Mth.PI) * weight);
        float roll = arm.zRot - 0.4F * Mth.sin(p * Mth.PI) * weight;
        float reach = wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeCarry.reach(player, hand);
        // Shoulder reach shares the arm spring so the target change retains angular velocity.
        pitch = Mth.lerp(reach, pitch, -0.60F);
        yaw = Mth.lerp(reach, yaw, sign * 0.65F);
        roll = Mth.lerp(reach, roll, sign * 0.35F);
        Pose pose = model.pose;
        if (!model.initialized) {
            pose.x.reset(arm.x);
            pose.y.reset(arm.y);
            pose.z.reset(arm.z);
            pose.pitch.reset(pitch);
            pose.yaw.reset(yaw);
            pose.roll.reset(roll);
            model.initialized = true;
        } else {
            double dt = Math.min(0.5D, Math.max(0.0D, state.timeSeconds - model.lastTime));
            pose.advance(arm.x, arm.y, arm.z, nearestAngle(pose.pitch.value, pitch),
                    nearestAngle(pose.yaw.value, yaw), nearestAngle(pose.roll.value, roll), dt, 28.0D);
        }
        model.lastTime = state.timeSeconds;
        arm.x = pose.x.value;
        arm.y = pose.y.value;
        arm.z = pose.z.value;
        arm.xRot = pose.pitch.value;
        arm.yRot = pose.yaw.value;
        arm.zRot = pose.roll.value;
    }

    private static float nearestAngle(float current, float target) {
        return current + (float) Math.IEEEremainder(target - current, Math.PI * 2.0D);
    }
}
