package wakaba.hiiro.fuckrainmelody.eot;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import wakaba.hiiro.fuckrainmelody.init.ModInit;
import wakaba.hiiro.fuckrainmelody.item.EndOfTimeItem;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

public final class EndOfTimeState {
    private static final Map<Level, Set<UUID>> CASTERS = new WeakHashMap<>();

    private EndOfTimeState() {}

    public static boolean isFrozen(Level level) {
        Set<UUID> casters = CASTERS.get(level);
        return casters != null && !casters.isEmpty();
    }

    public static boolean canTick(Entity entity) {
        if (entity instanceof EndOfTimeLightning) return true;
        if (entity.level().isClientSide) return wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeClient.canTick(entity);
        Set<UUID> casters = CASTERS.get(entity.level());
        return casters == null || casters.isEmpty() || casters.contains(entity.getUUID());
    }

    public static void begin(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        boolean wasFrozen = isFrozen(level);
        if (!CASTERS.computeIfAbsent(level, ignored -> new LinkedHashSet<>()).add(player.getUUID())) return;
        if (!wasFrozen) EndOfTimeBorderClock.freeze(level.getWorldBorder());
        broadcast(level, false);
    }

    public static void reconcile(ServerLevel level) {
        Set<UUID> casters = CASTERS.get(level);
        if (casters == null) return;
        boolean changed = casters.removeIf(uuid -> {
            Entity entity = level.getEntity(uuid);
            return !(entity instanceof ServerPlayer player) || !player.isAlive()
                    || !player.isUsingItem() || !(player.getUseItem().getItem() instanceof EndOfTimeItem);
        });
        if (changed) {
            if (casters.isEmpty()) {
                CASTERS.remove(level);
                EndOfTimeBorderClock.thaw(level.getWorldBorder());
            }
            broadcast(level, false);
        }
    }

    public static int[] owners(ServerLevel level) {
        Set<UUID> casters = CASTERS.get(level);
        if (casters == null) return new int[0];
        return casters.stream().map(level::getEntity).filter(entity -> entity != null)
                .mapToInt(Entity::getId).toArray();
    }

    private static void broadcast(ServerLevel level, boolean released) {
        EndOfTimeNetwork.State packet = new EndOfTimeNetwork.State(level.dimension().location(), owners(level), released);
        for (ServerPlayer player : level.players()) EndOfTimeNetwork.send(player, packet);
    }

    public static void release(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Set<UUID> casters = CASTERS.get(level);
        if (casters == null || !casters.remove(player.getUUID())) return;
        if (casters.isEmpty()) {
            CASTERS.remove(level);
            EndOfTimeBorderClock.thaw(level.getWorldBorder());
        }
        broadcast(level, true);
        ArrayList<Entity> targets = new ArrayList<>();
        ArrayList<Vec3> positions = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity != player && !entity.isRemoved() && !(entity instanceof EndOfTimeLightning)) {
                targets.add(entity);
                positions.add(entity.position());
            }
        }
        for (Vec3 position : positions) lightning(level, position);
        Vec3 origin = player.position();
        ArrayList<Vec3> ground = new ArrayList<>();
        Set<BlockPos> columns = new java.util.HashSet<>();
        for (int i = 0; i < 480 && ground.size() < 20; ++i) {
            double angle = level.random.nextDouble() * Math.PI * 2.0;
            double radius = Math.sqrt(64.0 + level.random.nextDouble() * (4096.0 - 64.0));
            int x = (int) Math.floor(origin.x + Math.cos(angle) * radius);
            int z = (int) Math.floor(origin.z + Math.sin(angle) * radius);
            if (!columns.add(new BlockPos(x, 0, z))) continue;
            Vec3 position = ground(level, x, z, player.getBlockY());
            if (position == null) continue;
            boolean separated = true;
            for (Vec3 previous : ground) {
                double dx = previous.x - position.x, dz = previous.z - position.z;
                if (dx * dx + dz * dz < 16.0) { separated = false; break; }
            }
            if (separated) ground.add(position);
        }
        if (ground.isEmpty()) {
            Vec3 position = ground(level, player.getBlockX(), player.getBlockZ(), player.getBlockY());
            if (position != null) ground.add(position);
        }
        int available = ground.size();
        for (int i = 0; available > 0 && i < 20; ++i) lightning(level, ground.get(i % available));
        for (Entity target : targets) {
            if (!(target instanceof Player)) target.setRemoved(Entity.RemovalReason.DISCARDED);
        }
    }

    private static void lightning(ServerLevel level, Vec3 position) {
        EndOfTimeLightning lightning = ModInit.ENDOFTIME_LIGHTNING.get().create(level);
        if (lightning != null) {
            lightning.moveTo(position);
            level.addFreshEntity(lightning);
        }
    }

    private static Vec3 ground(ServerLevel level, int x, int z, int playerY) {
        BlockPos column = new BlockPos(x, playerY, z);
        if (!level.hasChunkAt(column)) return null;
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        int top = surface;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(x, playerY + 2, z);
        if (surface > playerY + 3 && level.getBlockState(cursor).getCollisionShape(level, cursor).isEmpty()) top = playerY + 3;
        for (int y = top; y >= level.getMinBuildHeight(); --y) {
            cursor.set(x, y, z);
            VoxelShape shape = level.getBlockState(cursor).getCollisionShape(level, cursor);
            if (shape.isEmpty()) continue;
            double height = shape.max(net.minecraft.core.Direction.Axis.Y);
            BlockPos above = cursor.above();
            if (height >= 1.0 && !level.getBlockState(above).getCollisionShape(level, above).isEmpty()) continue;
            return new Vec3(x + 0.5, y + height, z + 0.5);
        }
        return null;
    }
}
