package wakaba.hiiro.fuckrainmelody.client.eot;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import wakaba.hiiro.fuckrainmelody.eot.EndOfTimeBorderClock;
import wakaba.hiiro.fuckrainmelody.item.EndOfTimeItem;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

public final class EndOfTimeClient {
    private static final long EPOCH = System.nanoTime();
    private static final Set<Integer> OWNERS = new HashSet<>();
    private static final Map<Entity, Pending> PENDING = new IdentityHashMap<>();
    private static ClientLevel level;
    private static long began;
    private static long ended;
    private static long released;
    private static float endCharge;
    private static float frozenPartial;
    private static float lastWorldPartial;
    private static boolean hasWorldFrame;
    private static boolean resumePending;
    private static boolean predicted;

    private EndOfTimeClient() {}

    public static boolean isFrozen() {
        return !OWNERS.isEmpty();
    }

    public static boolean isExempt(Entity entity) {
        return entity instanceof wakaba.hiiro.fuckrainmelody.eot.EndOfTimeLightning || OWNERS.contains(entity.getId());
    }

    public static boolean canTick(Entity entity) {
        return !isFrozen() || isExempt(entity);
    }

    public static float effectTime() {
        return (System.nanoTime() - EPOCH) / 1.0E9F;
    }

    public static float charge() {
        if (isFrozen()) {
            float t = Math.min(1.0F, (System.nanoTime() - began) / 1.5E9F);
            return t * t * (3.0F - 2.0F * t);
        }
        if (ended == 0) return 0;
        float t = Math.max(0, 1.0F - (System.nanoTime() - ended) / 6.5E8F);
        return endCharge * t * t;
    }

    public static float rainAmount() {
        if (isFrozen()) return 0.25F + 0.75F * charge();
        if (ended == 0) return 0;
        return Math.max(0, 1.0F - (System.nanoTime() - ended) / 5.0E8F) * (0.25F + 0.75F * endCharge);
    }

    public static float releaseAge() {
        return released == 0 ? -1 : (System.nanoTime() - released) / 1.0E9F;
    }

    public static float worldPartialTick(float normal) {
        return isFrozen() || resumePending ? frozenPartial : normal;
    }

    public static void beginFrame(float normal) {
        Minecraft mc = Minecraft.getInstance();
        if (level != mc.level) reset();
        level = mc.level;
        if (!isFrozen() && !resumePending) {
            lastWorldPartial = normal;
            hasWorldFrame = true;
        }
    }

    public static void beforeTick() {
        Minecraft mc = Minecraft.getInstance();
        if (level != mc.level) reset();
        level = mc.level;
        if (predicted && mc.player != null && (!mc.player.isUsingItem()
                || !(mc.player.getUseItem().getItem() instanceof EndOfTimeItem))) {
            endLocal(mc.player, false);
        }
    }

    public static void afterTick() {
        if (!isFrozen()) resumePending = false;
    }

    public static void predictBegin(Player player) {
        level = (ClientLevel) player.level();
        predicted = true;
        boolean wasFrozen = isFrozen();
        if (OWNERS.add(player.getId())) flushPending(player);
        if (!wasFrozen) start();
    }

    public static void predictRelease(Player player) {
        endLocal(player, true);
    }

    private static void endLocal(Player player, boolean release) {
        boolean wasFrozen = isFrozen();
        float amount = charge();
        predicted = false;
        OWNERS.remove(player.getId());
        if (release) released = System.nanoTime();
        if (wasFrozen && !isFrozen()) finish(amount);
    }

    public static void acceptAvailability(ResourceLocation dimension, int owner, boolean available) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !mc.level.dimension().location().equals(dimension)) return;
        if (level != mc.level) reset();
        level = mc.level;
        EndOfTimeCarry.acceptAvailability(owner, available);
    }

    public static void acceptState(ResourceLocation dimension, int[] owners, boolean release) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !mc.level.dimension().location().equals(dimension)) return;
        if (level != mc.level) reset();
        level = mc.level;
        boolean wasFrozen = isFrozen();
        float amount = charge();
        OWNERS.clear();
        for (int owner : owners) {
            if (mc.player != null && owner == mc.player.getId() && !mc.player.isUsingItem()) continue;
            OWNERS.add(owner);
            Entity caster = level.getEntity(owner);
            if (caster != null) flushPending(caster);
        }
        if (!wasFrozen && isFrozen()) start();
        if (wasFrozen && !isFrozen()) finish(amount);
        if (release) released = System.nanoTime();
    }

    private static void start() {
        began = System.nanoTime();
        ended = 0;
        released = 0;
        frozenPartial = hasWorldFrame ? lastWorldPartial : Minecraft.getInstance().getFrameTime();
        resumePending = false;
        if (level != null) EndOfTimeBorderClock.freeze(level.getWorldBorder());
    }

    private static void finish(float amount) {
        endCharge = amount;
        ended = System.nanoTime();
        resumePending = true;
        if (level != null) EndOfTimeBorderClock.thaw(level.getWorldBorder());
        for (Map.Entry<Entity, Pending> entry : PENDING.entrySet()) {
            if (!entry.getKey().isRemoved()) entry.getValue().apply(entry.getKey());
        }
        PENDING.clear();
    }

    private static void flushPending(Entity entity) {
        Pending pending = PENDING.remove(entity);
        if (pending != null && !entity.isRemoved()) pending.apply(entity);
    }

    public static void move(Entity entity, double x, double y, double z, float yaw, float pitch, int steps,
                            boolean teleport, boolean position, boolean rotation) {
        if (canTick(entity)) entity.lerpTo(x, y, z, yaw, pitch, steps, teleport);
        else {
            Pending pending = PENDING.computeIfAbsent(entity, ignored -> new Pending());
            Move previous = pending.move;
            if (previous != null) {
                if (!position) { x = previous.x; y = previous.y; z = previous.z; }
                if (!rotation) { yaw = previous.yaw; pitch = previous.pitch; }
                teleport |= previous.teleport;
            }
            pending.move = new Move(x, y, z, yaw, pitch, steps, teleport);
        }
    }

    public static void head(Entity entity, float yaw, int steps) {
        if (canTick(entity)) entity.lerpHeadTo(yaw, steps);
        else {
            Pending pending = PENDING.computeIfAbsent(entity, ignored -> new Pending());
            pending.head = yaw;
            pending.headSteps = steps;
        }
    }

    public static void motion(Entity entity, double x, double y, double z) {
        if (canTick(entity)) entity.lerpMotion(x, y, z);
        else PENDING.computeIfAbsent(entity, ignored -> new Pending()).motion = new Vec3(x, y, z);
    }

    public static void ground(Entity entity, boolean grounded) {
        if (canTick(entity)) entity.setOnGround(grounded);
        else PENDING.computeIfAbsent(entity, ignored -> new Pending()).ground = grounded;
    }

    public static void metadata(SynchedEntityData data, java.util.List<SynchedEntityData.DataValue<?>> values) {
        if (canTick(data.entity)) data.assignValues(values);
        else {
            Pending pending = PENDING.computeIfAbsent(data.entity, ignored -> new Pending());
            for (SynchedEntityData.DataValue<?> value : values) pending.metadata.put(value.id(), value);
        }
    }

    public static void reset() {
        if (level != null) EndOfTimeBorderClock.thaw(level.getWorldBorder());
        OWNERS.clear();
        PENDING.clear();
        EndOfTimeCarry.reset();
        EndOfTimeTrails.reset();
        EndOfTimeDrop.reset();
        EndOfTimeView.beginFrame();
        level = Minecraft.getInstance().level;
        began = ended = released = 0;
        endCharge = 0;
        hasWorldFrame = resumePending = predicted = false;
    }

    private record Move(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {}

    private static final class Pending {
        private Move move;
        private Float head;
        private int headSteps;
        private Vec3 motion;
        private Boolean ground;
        private final Map<Integer, SynchedEntityData.DataValue<?>> metadata = new java.util.LinkedHashMap<>();

        private void apply(Entity entity) {
            if (!metadata.isEmpty()) entity.getEntityData().assignValues(new java.util.ArrayList<>(metadata.values()));
            if (move != null) entity.lerpTo(move.x, move.y, move.z, move.yaw, move.pitch, move.steps, move.teleport);
            if (head != null) entity.lerpHeadTo(head, headSteps);
            if (motion != null) entity.lerpMotion(motion.x, motion.y, motion.z);
            if (ground != null) entity.setOnGround(ground);
        }
    }
}
