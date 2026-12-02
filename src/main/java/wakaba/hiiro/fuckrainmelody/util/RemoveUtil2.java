package wakaba.hiiro.fuckrainmelody.util;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.entity.EntityLookup;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;

import net.minecraft.world.BossEvent;
import net.minecraft.util.ClassInstanceMultiMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.control.Control;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityInLevelCallback;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.SectionPos;
import net.minecraft.util.ClassInstanceMultiMap;
import net.minecraft.world.level.entity.EntitySection;
import net.minecraft.world.level.entity.EntityTickList;
import net.minecraft.world.level.entity.TransientEntitySectionManager;

import net.minecraft.world.level.entity.LevelEntityGetter;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.ref.Reference;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.AbstractList;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicMarkableReference;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.concurrent.atomic.AtomicStampedReference;


public final class RemoveUtil2 {
    private static final String TAG = "[killgan]";
    private static final String HOST_PACKAGE = hostPackage();

    private static String hostPackage() {
        String pkg = RemoveUtil2.class.getPackageName();
        int dot = pkg.lastIndexOf('.');
        return dot > 0 ? pkg.substring(0, dot) : pkg;
    }
    private static final Set<String> SERVER_STATIC_KEYS =
            Collections.synchronizedSet(new HashSet<>());
    private static final int MAX_NODES = 1_500_000;
    private static final int HEAP_NODE_LIMIT =
            Integer.getInteger("killgansword.clearNodes", 800_000);
    private static final int CLIENT_NODE_LIMIT =
            Integer.getInteger("killgansword.clientNodes", 800_000);
    private static final long CLIENT_MAX_MILLIS =
            Long.getLong("killgansword.clientMillis", 8_000L);
    private static final int CASCADE_NODE_LIMIT =
            Integer.getInteger("killgansword.cascadeNodes", 250_000);
    private static final long CASCADE_MAX_MILLIS =
            Long.getLong("killgansword.cascadeMillis", 2_500L);
    private static final long MAX_MILLIS = 10_000L;
    private static final int LOG_LIMIT = 300;
    private static final int MAX_CONTAINER_DEPTH = 12;
    private static final int SHALLOW_LIMIT = 64;

    private RemoveUtil2() {
    }

    /** 清单个实体；返回删掉的引用数。 */
    public static int clear(Entity target) {
        if (target == null) {
            log("clear(null) 跳过");
            return 0;
        }
        return clearRaw(target, target.getId(), target.getUUID(),
                target.getStringUUID(), target instanceof Player);
    }

    /** 通用入口：目标不一定是 Entity；id/uuid 只用于按 key 匹配。 */
    public static int clearRaw(Object target, int targetId, UUID targetUuid, String targetUuidString) {
        return clearRaw(target, targetId, targetUuid, targetUuidString, false);
    }

    private static int clearRaw(Object target, int targetId, UUID targetUuid,
                                String targetUuidString, boolean targetIsPlayer) {
        if (target == null || targetUuid == null) {
            log("clearRaw(null target/uuid) 跳过");
            return 0;
        }
        return new Scan(target, targetId, targetUuid, targetUuidString,
                targetIsPlayer, true, false, true).run(true);
    }

    /** 清当前 server 所有维度（默认跳过玩家）。 */
    public static int clearAll() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server == null ? 0 : clearAll(server, false);
    }

    /** 清一个维度，默认跳过玩家。 */
    public static int clearAll(ServerLevel level) {
        return clearAll(level, false);
    }

    /** 清一个 server 的所有维度，默认跳过玩家。 */
    public static int clearAll(MinecraftServer server) {
        return clearAll(server, false);
    }

    public static int clearAll(MinecraftServer server, boolean includePlayers) {
        if (server == null) {
            log("clearAll(null server) 跳过");
            return 0;
        }
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        List<TargetInfo> infos = new ArrayList<>();
        int skipped = 0;
        for (ServerLevel level : server.getAllLevels()) {
            try {
                skipped = addEntities(level.getEntities().getAll(), seen, infos,
                        includePlayers, skipped);
                try {
                    skipped = addEntities(level.getAllEntities(), seen, infos,
                            includePlayers, skipped);
                } catch (Throwable ignored) {
                }
            } catch (Throwable failure) {
                log("收集实体失败 " + level.dimension().location() + ": " + failure);
            }
        }
        if (infos.isEmpty()) {
            log("clearAll 全维度 无目标 跳过玩家=" + skipped);
            return 0;
        }
        boolean verbose = infos.size() <= 8;
        log("clearAll 全维度 目标=" + infos.size() + " 跳过玩家=" + skipped
                + (verbose ? "（详细日志）" : "（只打印汇总，单目标明细关闭）"));
        long start = System.nanoTime();
        int total = new Scan(infos, verbose, false, true).run(verbose);
        for (int pass = 0; pass < 1; pass++) {
            Set<Object> seenAgain = Collections.newSetFromMap(new IdentityHashMap<>());
            List<TargetInfo> again = new ArrayList<>();
            int skippedAgain = 0;
            for (ServerLevel level : server.getAllLevels()) {
                try {
                    skippedAgain = addEntities(level.getEntities().getAll(), seenAgain, again,
                            includePlayers, skippedAgain);
                    skippedAgain = addEntities(level.getAllEntities(), seenAgain, again,
                            includePlayers, skippedAgain);
                } catch (Throwable ignored) {
                }
            }
            if (again.isEmpty()) {
                break;
            }
            log("补扫 目标=" + again.size());
            total += new Scan(again, false, false, true).run(false);
        }
        try {
            server.saveEverything(true, true, true);
            log("已保存世界，防止重进后从存档复活");
        } catch (Throwable failure) {
            log("保存世界失败: " + failure);
        }
        log("clearAll 全维度 完成 实体=" + infos.size() + " 引用=" + total
                + " 用时=" + (System.nanoTime() - start) / 1_000_000L + "ms");
        return total;
    }

    public static int clearAll(ServerLevel level, boolean includePlayers) {
        if (level == null) {
            return 0;
        }
        List<Entity> targets = new ArrayList<>();
        int skipped = 0;
        try {
            Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
            skipped = addEntityTargets(level.getEntities().getAll(), seen, targets, includePlayers, skipped);
            try {
                skipped = addEntityTargets(level.getAllEntities(), seen, targets,
                        includePlayers, skipped);
            } catch (Throwable ignored) {
            }
        } catch (Throwable failure) {
            log("收集实体失败 " + failure);
        }
        if (targets.isEmpty()) {
            log("clearAll 维度=" + level.dimension().location() + " 无目标 跳过玩家=" + skipped);
            return 0;
        }
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        List<TargetInfo> infos = new ArrayList<>();
        for (Entity entity : targets) {
            if (!seen.add(entity)) {
                continue;
            }
            infos.add(new TargetInfo(entity, entity.getId(), entity.getUUID(),
                    entity.getStringUUID(), entity instanceof Player));
        }
        targets.clear();
        if (infos.isEmpty()) {
            return 0;
        }
        boolean verbose = infos.size() <= 8;
        log("clearAll 维度=" + level.dimension().location()
                + " 目标=" + infos.size() + " 跳过玩家=" + skipped
                + (verbose ? "（详细日志）" : "（只打印汇总，单目标明细关闭）"));
        long start = System.nanoTime();
        int total = new Scan(infos, verbose, false, true).run(verbose);
        log("clearAll 完成 维度=" + level.dimension().location()
                + " 实体=" + infos.size() + " 引用=" + total
                + " 用时=" + (System.nanoTime() - start) / 1_000_000L + "ms");
        return total;
    }

    private static void detachServerEntity(Entity entity) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return;
        }
        try {
            PersistentEntitySectionManager<Entity> manager = level.entityManager;
            for (EntitySection<Entity> section : manager.sectionStorage.sections.values()) {
                removeFromSectionMultiMap(section.storage, entity);
            }
            EntitySection<Entity> current = manager.sectionStorage.getSection(
                    SectionPos.asLong(entity.blockPosition()));
            if (current != null) {
                removeFromSectionMultiMap(current.storage, entity);
            }
            EntityTickList ticking = level.entityTickList;
            ticking.active.remove(entity.getId());
            ticking.passive.remove(entity.getId());
            EntityLookup<Entity> visible = manager.visibleEntityStorage;
            visible.byId.remove(entity.getId());
            visible.byUuid.remove(entity.getUUID());
            manager.knownUuids.remove(entity.getUUID());
            ChunkMap chunkMap = level.chunkSource.chunkMap;
            chunkMap.entityMap.remove(entity.getId());
            if (entity instanceof Mob mob) {
                level.navigatingMobs.remove(mob);
            }
            entity.levelCallback = EntityInLevelCallback.NULL;
        } catch (Throwable failure) {
            log("服务端直接摘除失败 " + entity.getClass().getName() + ": " + failure);
        }
    }

    private static void removeFromSectionMultiMap(ClassInstanceMultiMap<Entity> storage,
                                                   Entity entity) {
        for (List<Entity> list : storage.byClass.values()) {
            list.removeIf(candidate -> candidate == entity);
        }
    }

    private static int addEntities(Iterable<Entity> entities, Set<Object> seen,
                                   List<TargetInfo> infos, boolean includePlayers,
                                   int skipped) {
        if (entities == null) {
            return skipped;
        }
        for (Entity entity : entities) {
            if (entity == null) {
                continue;
            }
            if (!includePlayers && entity instanceof Player) {
                skipped++;
                continue;
            }
            if (seen.add(entity)) {
                infos.add(new TargetInfo(entity, entity.getId(), entity.getUUID(),
                        entity.getStringUUID(), entity instanceof Player));
            }
        }
        return skipped;
    }

    private static int addEntityTargets(Iterable<Entity> entities, Set<Object> seen,
                                        List<Entity> targets, boolean includePlayers,
                                        int skipped) {
        if (entities == null) {
            return skipped;
        }
        for (Entity entity : entities) {
            if (entity == null) {
                continue;
            }
            if (!includePlayers && entity instanceof Player) {
                skipped++;
                continue;
            }
            if (seen.add(entity)) {
                targets.add(entity);
            }
        }
        return skipped;
    }

    private static void log(String message) {
        System.out.println(TAG + " " + message);
    }

    private static boolean isHostClass(Class<?> type) {
        String name = type.getName();
        return name.equals(HOST_PACKAGE) || name.startsWith(HOST_PACKAGE + ".");
    }

    /** 模组可能把 ClientLevel 的天空 Effect 换成自己的类；按同包根静态原值或原版默认值还原。 */
    static void restoreClientSkyEffects() {
        try {
            Class<?> mcClass = Class.forName("net.minecraft.client.Minecraft");
            Object minecraft = Scan.findMinecraftInstance(mcClass);
            Object level = minecraft == null ? null : Scan.findMinecraftLevel(mcClass, minecraft);
            if (level == null) {
                return;
            }
            Class<?> effectsType = Class.forName(
                    "net.minecraft.client.renderer.DimensionSpecialEffects");
            Field effectsField = null;
            for (Field field : fieldsOf(level.getClass())) {
                if (!Modifier.isStatic(field.getModifiers())
                        && effectsType.isAssignableFrom(field.getType())) {
                    effectsField = field;
                    break;
                }
            }
            if (effectsField == null) {
                return;
            }
            Object current = read(level, effectsField);
            if (current == null || isRealPlatformClass(current.getClass())) {
                return;
            }
            Object replacement = findOriginalEffects(effectsType, current.getClass());
            if (replacement == null) {
                replacement = defaultEffects(effectsType, level);
            }
            if (replacement != null && write(level, effectsField, replacement)) {
                log("恢复客户端天空效果 " + current.getClass().getName()
                        + " -> " + replacement.getClass().getName());
            }
        } catch (Throwable failure) {
            log("恢复客户端天空效果失败: " + failure);
        }
    }

    private static Object findOriginalEffects(Class<?> effectsType, Class<?> currentType) {
        Class<?>[] all = NativeRefs.loadedClasses();
        if (all == null) {
            return null;
        }
        String root = Scan.packageRoot(currentType.getName().replace('.', '/'));
        if (root.isEmpty()) {
            return null;
        }
        for (Class<?> type : all) {
            if (type == null || isRealPlatformClass(type)) {
                continue;
            }
            String internal = type.getName().replace('.', '/');
            if (!internal.startsWith(root + "/")) {
                continue;
            }
            for (Field field : fieldsOf(type)) {
                if (!Modifier.isStatic(field.getModifiers())
                        || !effectsType.isAssignableFrom(field.getType())) {
                    continue;
                }
                Object value = read(type, field);
                if (value != null && isRealPlatformClass(value.getClass())) {
                    return value;
                }
            }
        }
        return null;
    }

    private static Object defaultEffects(Class<?> effectsType, Object level) {
        String nested = "OverworldEffects";
        try {
            for (Method method : level.getClass().getMethods()) {
                if (method.getParameterCount() != 0
                        || !method.getReturnType().getName()
                        .equals("net.minecraft.resources.ResourceKey")) {
                    continue;
                }
                String dimension = String.valueOf(method.invoke(level));
                if (dimension.contains("the_nether")) {
                    nested = "NetherEffects";
                } else if (dimension.contains("the_end")) {
                    nested = "EndEffects";
                }
                break;
            }
        } catch (Throwable ignored) {
        }
        try {
            Class<?> type = Class.forName(effectsType.getName() + "$" + nested);
            Constructor<?> constructor = type.getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor.newInstance();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean isMcPlatformName(String name) {
        return name.startsWith("net.minecraft.") || name.startsWith("net.minecraftforge.")
                || name.startsWith("com.mojang.") || name.startsWith("cpw.mods.");
    }

    private static final Set<String> PLATFORM_SOURCES = platformSources();

    private static Set<String> platformSources() {
        Set<String> sources = new HashSet<>();
        for (Class<?> anchor : new Class<?>[]{Entity.class, MinecraftServer.class, MinecraftForge.class}) {
            try {
                java.security.CodeSource codeSource = anchor.getProtectionDomain().getCodeSource();
                if (codeSource != null && codeSource.getLocation() != null) {
                    sources.add(codeSource.getLocation().toString());
                }
            } catch (Throwable ignored) {
            }
        }
        return sources;
    }

    private static String codeSourceLocation(Class<?> type) {
        try {
            java.security.CodeSource codeSource = type.getProtectionDomain().getCodeSource();
            return codeSource == null || codeSource.getLocation() == null
                    ? null : codeSource.getLocation().toString();
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** 包名可以伪造，原版边界必须看模块/CodeSource。 */
    private static final ClassValue<Boolean> REAL_PLATFORM_CACHE = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            return computeRealPlatformClass(type);
        }
    };

    private static boolean isRealPlatformClass(Class<?> type) {
        return type != null && REAL_PLATFORM_CACHE.get(type);
    }

    private static boolean computeRealPlatformClass(Class<?> type) {
        String name = type.getName();
        if (name.startsWith("java.") || name.startsWith("javax.") || name.startsWith("jdk.")
                || name.startsWith("sun.") || name.startsWith("com.sun.")) {
            return true;
        }
        if (type.isHidden()) {
            return false;
        }
        if (name.startsWith("net.minecraft.") || name.startsWith("net.minecraftforge.")) {
            Module module = type.getModule();
            if (module != null && module.isNamed()) {
                String moduleName = module.getName();
                if ("minecraft".equals(moduleName) || "forge".equals(moduleName)
                        || "minecraftforge".equals(moduleName)) {
                    return true;
                }
            }
            if (PLATFORM_SOURCES.isEmpty()) {
                return true;
            }
            String location = codeSourceLocation(type);
            return location != null && PLATFORM_SOURCES.contains(location);
        }
        return isPlatformName(name);
    }

    private static boolean isMcPlatformClass(Class<?> type) {
        if (type == null || type.isHidden()) {
            return false;
        }
        return isMcPlatformName(type.getName()) && isRealPlatformClass(type);
    }

    private static boolean isPlatformName(String name) {
        return name.startsWith("java.") || name.startsWith("javax.")
                || name.startsWith("jdk.") || name.startsWith("sun.")
                || name.startsWith("com.sun.")
                || name.startsWith("net.minecraft.") || name.startsWith("net.minecraftforge.")
                || name.startsWith("com.mojang.")
                || name.startsWith("cpw.mods.")
                || name.startsWith("org.lwjgl.") || name.startsWith("it.unimi.")
                || name.startsWith("io.netty.") || name.startsWith("org.slf4j.")
                || name.startsWith("org.apache.") || name.startsWith("com.google.")
                || name.startsWith("org.objectweb.asm.") || name.startsWith("com.electronwill.")
                || name.startsWith("org.jetbrains.") || name.startsWith("org.intellij.")
                || name.startsWith("org.antlr.") || name.startsWith("org.openjdk.")
                || name.startsWith("oshi.") || name.startsWith("com.ibm.icu.")
                || name.startsWith("joptsimple.") || name.startsWith("net.jodah.")
                || name.startsWith("org.spongepowered.");
    }

    private static Class<?> shieldValueTypeOf(java.lang.reflect.Type type) {
        if (type instanceof java.lang.reflect.ParameterizedType parameterized) {
            Class<?> raw = rawTypeOf(parameterized.getRawType());
            java.lang.reflect.Type[] arguments = parameterized.getActualTypeArguments();
            if (raw != null && Map.class.isAssignableFrom(raw) && arguments.length > 1) {
                return rawTypeOf(arguments[1]);
            }
            return null;
        }
        if (type instanceof java.lang.reflect.GenericArrayType arrayType) {
            return shieldValueTypeOf(arrayType.getGenericComponentType());
        }
        return null;
    }

    private static Class<?> rawTypeOf(java.lang.reflect.Type type) {
        if (type instanceof Class<?> clazz) {
            return clazz;
        }
        if (type instanceof java.lang.reflect.ParameterizedType parameterized) {
            return rawTypeOf(parameterized.getRawType());
        }
        if (type instanceof java.lang.reflect.WildcardType wildcard) {
            for (java.lang.reflect.Type bound : wildcard.getUpperBounds()) {
                Class<?> raw = rawTypeOf(bound);
                if (raw != null) {
                    return raw;
                }
            }
        }
        if (type instanceof java.lang.reflect.TypeVariable<?> variable) {
            for (java.lang.reflect.Type bound : variable.getBounds()) {
                Class<?> raw = rawTypeOf(bound);
                if (raw != null) {
                    return raw;
                }
            }
        }
        return null;
    }

    /** 泛型签名里是否出现 Entity（含包着 Entity 的模组 wrapper）。 */
    private static boolean mentionsEntity(java.lang.reflect.Type type,
                                          Set<java.lang.reflect.Type> seen, int depth) {
        if (type == null || depth > 4) {
            return false;
        }
        if (type instanceof Class<?> clazz) {
            if (Entity.class.isAssignableFrom(clazz)) {
                return true;
            }
            if (clazz.isPrimitive() || clazz.isEnum() || isPlatformName(clazz.getName())
                    || !seen.add(type)) {
                return false;
            }
            for (Field field : fieldsOf(clazz)) {
                if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) {
                    continue;
                }
                if (mentionsEntity(field.getGenericType(), seen, depth + 1)) {
                    return true;
                }
            }
            return false;
        }
        if (type instanceof java.lang.reflect.ParameterizedType parameterized) {
            for (java.lang.reflect.Type argument : parameterized.getActualTypeArguments()) {
                if (mentionsEntity(argument, seen, depth + 1)) {
                    return true;
                }
            }
            return mentionsEntity(parameterized.getRawType(), seen, depth + 1);
        }
        if (type instanceof java.lang.reflect.GenericArrayType arrayType) {
            return mentionsEntity(arrayType.getGenericComponentType(), seen, depth + 1);
        }
        if (type instanceof java.lang.reflect.WildcardType wildcard) {
            for (java.lang.reflect.Type bound : wildcard.getUpperBounds()) {
                if (mentionsEntity(bound, seen, depth + 1)) {
                    return true;
                }
            }
            for (java.lang.reflect.Type bound : wildcard.getLowerBounds()) {
                if (mentionsEntity(bound, seen, depth + 1)) {
                    return true;
                }
            }
            return false;
        }
        if (type instanceof java.lang.reflect.TypeVariable<?> variable) {
            for (java.lang.reflect.Type bound : variable.getBounds()) {
                if (mentionsEntity(bound, seen, depth + 1)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 实例对象是否值得继续扫字段；只排除 JDK、客户端和明确的大对象库。 */
    private static final ClassValue<Boolean> SKIPPABLE_CACHE = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            return computeSkippableHolder(type);
        }
    };

    private static boolean isPlatformTrackingComponent(Object value) {
        if (value == null) {
            return false;
        }
        String name = value.getClass().getName();
        return name.equals("net.minecraft.server.level.ServerEntity")
                || name.startsWith("net.minecraft.server.level.ChunkMap$TrackedEntity");
    }

    private static boolean isClientSideEntity(Object value) {
        if (!(value instanceof Entity entity)) {
            return false;
        }
        try {
            Level level = entity.level();
            return level != null && level.isClientSide();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isSpawnStateType(Class<?> type) {
        if (type == null) {
            return false;
        }
        if (EntityType.class.isAssignableFrom(type) || Level.class.isAssignableFrom(type)
                || CompoundTag.class.isAssignableFrom(type)) {
            return true;
        }
        String name = type.getName();
        if (name.equals("org.joml.Vector3f") || name.equals("org.joml.Quaternionf")) {
            return true;
        }
        if (type.isArray()) {
            Class<?> component = type.getComponentType();
            return component == long.class || component == int.class
                    || component == UUID.class;
        }
        return false;
    }

    private static boolean isOwnedAiComponent(Object value) {
        return value instanceof Goal || value instanceof Control;
    }

    private static boolean isSkippableHolder(Class<?> type) {
        return SKIPPABLE_CACHE.get(type);
    }

    private static boolean computeSkippableHolder(Class<?> type) {
        if (type.isPrimitive() || type == String.class || type == Class.class || type == UUID.class
                || type == Boolean.class || type == Character.class
                || Number.class.isAssignableFrom(type)
                || Enum.class.isAssignableFrom(type)
                || ClassLoader.class.isAssignableFrom(type)
                || Thread.class.isAssignableFrom(type)
                || ThreadGroup.class.isAssignableFrom(type)) {
            return true;
        }
        String name = type.getName();
        return name.startsWith("java.") || name.startsWith("javax.")
                || name.startsWith("jdk.") || name.startsWith("sun.")
                || name.startsWith("com.sun.")
                || name.startsWith("org.lwjgl.")
                || name.startsWith("io.netty.")
                || name.startsWith("org.slf4j.")
                || name.startsWith("org.apache.logging.")
                || name.startsWith("org.spongepowered.asm.")
                || name.startsWith("net.minecraft.client.")
                || name.startsWith("com.mojang.blaze3d.");
    }

    private interface Ref {
        boolean replace(Object replacement);

        String where();

        Class<?> expected();

        default boolean shieldable() {
            return false;
        }

        default boolean forceShield() {
            return false;
        }

        default Class<?> shieldValueType() {
            return null;
        }

        default boolean modOwned() {
            return false;
        }
    }

    private static final class FieldRef implements Ref {
        private final Object holder;
        private final Field field;
        private final Class<?> type;

        private FieldRef(Object holder, Field field) {
            this.holder = holder;
            this.field = field;
            this.type = field.getType();
        }

        @Override
        public boolean replace(Object replacement) {
            if (replacement != null && !this.type.isInstance(replacement)) {
                return false;
            }
            // 原版类声明的 Map 可能是渲染器/注册表，原位删可以，整张替换会踩坏原版
            if (replacement != null && Map.class.isAssignableFrom(this.type)
                    && isMcPlatformClass(this.field.getDeclaringClass())) {
                return false;
            }
            return write(this.holder, this.field, replacement);
        }

        @Override
        public String where() {
            return (Modifier.isStatic(this.field.getModifiers()) ? "static " : "")
                    + this.field.getDeclaringClass().getName() + "#" + this.field.getName();
        }

        @Override
        public Class<?> expected() {
            return this.type;
        }

        @Override
        public boolean shieldable() {
            Class<?> owner = this.field.getDeclaringClass();
            String name = owner.getName();
            return Modifier.isStatic(this.field.getModifiers())
                    && !isRealPlatformClass(owner)
                    && !name.equals(HOST_PACKAGE)
                    && !name.startsWith(HOST_PACKAGE + ".");
        }

        @Override
        public boolean forceShield() {
            if (!shieldable()) {
                return false;
            }
            try {
                return mentionsEntity(this.field.getGenericType(),
                        new HashSet<>(), 0);
            } catch (Throwable ignored) {
                return false;
            }
        }

        @Override
        public Class<?> shieldValueType() {
            try {
                return shieldValueTypeOf(this.field.getGenericType());
            } catch (Throwable ignored) {
                return null;
            }
        }

        @Override
        public boolean modOwned() {
            String name = this.field.getDeclaringClass().getName();
            return !isRealPlatformClass(this.field.getDeclaringClass())
                    && !name.equals(HOST_PACKAGE)
                    && !name.startsWith(HOST_PACKAGE + ".");
        }
    }

    private static final class ArrayRef implements Ref {
        private final Object array;
        private final int index;
        private final Class<?> component;
        private final boolean shieldable;
        private final boolean forceShield;
        private final Class<?> shieldValueType;
        private final boolean modOwned;

        private ArrayRef(Object array, int index) {
            this(array, index, false, false, null, false);
        }

        private ArrayRef(Object array, int index, boolean shieldable,
                         boolean forceShield, Class<?> shieldValueType, boolean modOwned) {
            this.array = array;
            this.index = index;
            this.component = array.getClass().getComponentType();
            this.shieldable = shieldable;
            this.forceShield = forceShield;
            this.shieldValueType = shieldValueType;
            this.modOwned = modOwned;
        }

        @Override
        public boolean replace(Object replacement) {
            try {
                if (replacement != null && !this.component.isInstance(replacement)) {
                    return false;
                }
                Array.set(this.array, this.index, replacement);
                return true;
            } catch (Throwable ignored) {
                return false;
            }
        }

        @Override
        public String where() {
            return "array " + this.component.getName() + "[" + this.index + "]";
        }

        @Override
        public Class<?> expected() {
            return this.component;
        }

        @Override
        public boolean shieldable() {
            return this.shieldable;
        }

        @Override
        public boolean forceShield() {
            return this.forceShield;
        }

        @Override
        public Class<?> shieldValueType() {
            return this.shieldValueType;
        }

        @Override
        public boolean modOwned() {
            return this.modOwned;
        }
    }

    private static final class MapValueRef implements Ref {
        private final Map<Object, Object> map;
        private final Object key;

        private MapValueRef(Map<Object, Object> map, Object key) {
            this.map = map;
            this.key = key;
        }

        @Override
        public boolean replace(Object replacement) {
            try {
                this.map.put(this.key, replacement);
                return true;
            } catch (Throwable first) {
                try {
                    this.map.remove(this.key);
                    return true;
                } catch (Throwable ignored) {
                    return false;
                }
            }
        }

        @Override
        public String where() {
            return "Map值 " + this.map.getClass().getName() + "[" + keyDesc(this.key) + "]";
        }

        @Override
        public Class<?> expected() {
            return null;
        }
    }

    private static final class CollectionRef implements Ref {
        private final Collection<Object> collection;
        private final Object element;

        private CollectionRef(Collection<Object> collection, Object element) {
            this.collection = collection;
            this.element = element;
        }

        @Override
        @SuppressWarnings("unchecked")
        public boolean replace(Object replacement) {
            try {
                if (this.collection instanceof List<?> list) {
                    List<Object> raw = (List<Object>) list;
                    for (int i = 0; i < raw.size(); i++) {
                        if (raw.get(i) == this.element) {
                            raw.set(i, replacement);
                            return true;
                        }
                    }
                    return false;
                }
                if (this.collection instanceof Set<?> && this.collection.remove(this.element)) {
                    if (replacement != null) {
                        this.collection.add(replacement);
                    }
                    return true;
                }
            } catch (Throwable ignored) {
            }
            return false;
        }

        @Override
        public String where() {
            return "集合元素 " + this.collection.getClass().getName();
        }

        @Override
        public Class<?> expected() {
            return null;
        }
    }

    private static final class OptionalRef implements Ref {
        private final Optional<Object> optional;

        private OptionalRef(Optional<Object> optional) {
            this.optional = optional;
        }

        @Override
        public boolean replace(Object replacement) {
            return OPTIONAL_VALUE != null && write(this.optional, OPTIONAL_VALUE, replacement);
        }

        @Override
        public String where() {
            return "Optional";
        }

        @Override
        public Class<?> expected() {
            return null;
        }
    }

    private static final class AtomicRef implements Ref {
        private final AtomicReference<Object> atomic;

        private AtomicRef(AtomicReference<Object> atomic) {
            this.atomic = atomic;
        }

        @Override
        public boolean replace(Object replacement) {
            try {
                this.atomic.set(replacement);
                return true;
            } catch (Throwable ignored) {
                return false;
            }
        }

        @Override
        public String where() {
            return "AtomicReference";
        }

        @Override
        public Class<?> expected() {
            return null;
        }
    }

    private static final class AtomicArrayRef implements Ref {
        private final AtomicReferenceArray<Object> array;
        private final int index;

        private AtomicArrayRef(AtomicReferenceArray<Object> array, int index) {
            this.array = array;
            this.index = index;
        }

        @Override
        public boolean replace(Object replacement) {
            try {
                this.array.set(this.index, replacement);
                return true;
            } catch (Throwable ignored) {
                return false;
            }
        }

        @Override
        public String where() {
            return "AtomicReferenceArray[" + this.index + "]";
        }

        @Override
        public Class<?> expected() {
            return null;
        }
    }

    private static final class AtomicMarkableRef implements Ref {
        private final AtomicMarkableReference<Object> atomic;
        private final boolean mark;

        private AtomicMarkableRef(AtomicMarkableReference<Object> atomic, boolean mark) {
            this.atomic = atomic;
            this.mark = mark;
        }

        @Override
        public boolean replace(Object replacement) {
            try {
                this.atomic.set(replacement, this.mark);
                return true;
            } catch (Throwable ignored) {
                return false;
            }
        }

        @Override
        public String where() {
            return "AtomicMarkableReference";
        }

        @Override
        public Class<?> expected() {
            return null;
        }
    }

    private static final class AtomicStampedRef implements Ref {
        private final AtomicStampedReference<Object> atomic;
        private final int stamp;

        private AtomicStampedRef(AtomicStampedReference<Object> atomic, int stamp) {
            this.atomic = atomic;
            this.stamp = stamp;
        }

        @Override
        public boolean replace(Object replacement) {
            try {
                this.atomic.set(replacement, this.stamp);
                return true;
            } catch (Throwable ignored) {
                return false;
            }
        }

        @Override
        public String where() {
            return "AtomicStampedReference";
        }

        @Override
        public Class<?> expected() {
            return null;
        }
    }

    private static final class TargetInfo {
        private final Object target;
        private final int id;
        private final UUID uuid;
        private final String uuidString;
        private final String uuidDashed;
        private final boolean player;
        private final String desc;

        private TargetInfo(Object target, int id, UUID uuid, String uuidString, boolean player) {
            this.target = target;
            this.id = id;
            this.uuid = uuid;
            this.uuidString = uuidString == null ? uuid.toString() : uuidString;
            this.uuidDashed = uuid.toString();
            this.player = player;
            this.desc = target.getClass().getName() + "#" + id + " uuid=" + uuid;
        }
    }

    private static final class Scan {
        private final Object target;
        private final boolean targetIsPlayer;
        private final boolean verbose;
        private final boolean clientScan;
        private final boolean allowCascade;
        private final Set<Object> cascadeCandidates =
                Collections.newSetFromMap(new IdentityHashMap<>());
        private final Set<BossEvent> bossEvents =
                Collections.newSetFromMap(new IdentityHashMap<>());
        private final int targetId;
        private final UUID targetUuid;
        private final String targetUuidString;
        private final String targetUuidDashed;
        private final String targetDesc;
        private final Set<Object> targets;
        private final IdentityHashMap<Object, TargetInfo> targetInfos;
        private final Set<UUID> targetUuids;
        private final Set<String> targetUuidStrings;
        private final Set<Integer> targetIds;
        private final Set<Long> targetLongKeys;

        private final IdentityHashMap<Object, Boolean> visited = new IdentityHashMap<>();
        private final Set<Object> cleaning = Collections.newSetFromMap(new IdentityHashMap<>());
        private final Set<Object> modContainers = Collections.newSetFromMap(new IdentityHashMap<>());
        private final Set<Object> deepScanned = Collections.newSetFromMap(new IdentityHashMap<>());
        private final IdentityHashMap<Class<?>, Field[]> fieldCache = new IdentityHashMap<>();
        private final IdentityHashMap<Class<?>, Field[]> instanceRefCache = new IdentityHashMap<>();
        private final IdentityHashMap<Class<?>, Field[]> staticRefCache = new IdentityHashMap<>();
        private final IdentityHashMap<Class<?>, Boolean> skipCache = new IdentityHashMap<>();
        private final Set<String> roots = new HashSet<>();
        private final Set<Class<?>> managerReset =
                Collections.newSetFromMap(new IdentityHashMap<>());
        private final Set<Object> savedDataReset =
                Collections.newSetFromMap(new IdentityHashMap<>());
        private final Set<Class<?>> classes = Collections.newSetFromMap(new IdentityHashMap<>());
        private final Set<ClassLoader> loaders = Collections.newSetFromMap(new IdentityHashMap<>());
        private final ArrayDeque<ClassLoader> pendingLoaders = new ArrayDeque<>();
        private final ArrayDeque<Object> queue = new ArrayDeque<>();
        private final long startNanos = System.nanoTime();

        private int nodes;
        private int nodeLimit = MAX_NODES;
        private long maxMillis = MAX_MILLIS;
        private int fields;
        private int cleared;
        private int replaced;
        private int failures;
        private int logs;
        private boolean nativeRefsHandled;
        private int loadedClasses;
        private int staticClasses;
        private int nativeClasses;
        private int hiddenClasses;
        private int fakePlatformClasses;
        private boolean budgetHit;
        private boolean noClassListWarned;
        private boolean nativeScanComplete;
        private boolean skipClassScan;
        private boolean targetPhantom;

        private Scan(Object target, int targetId, UUID targetUuid, String targetUuidString,
                     boolean targetIsPlayer, boolean verbose, boolean clientScan,
                     boolean allowCascade) {
            this(Collections.singletonList(new TargetInfo(target, targetId, targetUuid,
                    targetUuidString, targetIsPlayer)), verbose, clientScan, allowCascade);
        }

        private Scan(List<TargetInfo> infos, boolean verbose, boolean clientScan,
                     boolean allowCascade) {
            TargetInfo first = infos.get(0);
            this.target = first.target;
            this.targetIsPlayer = first.player;
            this.verbose = verbose;
            this.clientScan = clientScan;
            this.allowCascade = allowCascade;
            this.targetId = first.id;
            this.targetUuid = first.uuid;
            this.targetUuidString = first.uuidString;
            this.targetUuidDashed = first.uuidDashed;
            this.targetDesc = first.desc;
            this.targets = Collections.newSetFromMap(new IdentityHashMap<>());
            this.targetInfos = new IdentityHashMap<>();
            this.targetUuids = new HashSet<>();
            this.targetUuidStrings = new HashSet<>();
            this.targetIds = new HashSet<>();
            this.targetLongKeys = new HashSet<>();
            for (TargetInfo info : infos) {
                this.targets.add(info.target);
                this.targetInfos.put(info.target, info);
                this.targetUuids.add(info.uuid);
                this.targetUuidStrings.add(info.uuidString);
                this.targetUuidStrings.add(info.uuidDashed);
                this.targetIds.add(info.id);
                this.targetLongKeys.add(info.uuid.getMostSignificantBits()
                        + info.uuid.getLeastSignificantBits());
                collectTargetKeys(info.target);
                String root = packageRoot(info.target.getClass().getName().replace('.', '/'));
                if (!root.isEmpty()) {
                    this.roots.add(root);
                }
            }
            for (Object value : this.targets) {
                if (isSameRootPhantom(value)) {
                    this.targetPhantom = true;
                    break;
                }
            }
            this.nodeLimit = clientScan ? CLIENT_NODE_LIMIT : MAX_NODES;
            this.maxMillis = clientScan ? CLIENT_MAX_MILLIS : MAX_MILLIS;
        }

        private boolean isAnyTarget(Object value) {
            return value != null && this.targets.contains(value);
        }

        private boolean isTargetEntity(Object value) {
            if (value == null) {
                return false;
            }
            if (this.targets.contains(value)) {
                return true;
            }
            return value instanceof Entity && matchesTarget(value);
        }

        private boolean matchesTarget(Object value) {
            if (value == null) {
                return false;
            }
            if (this.targets.contains(value) || isTargetKey(value)) {
                return true;
            }
            if (value instanceof Entity entity) {
                UUID uuid = entity.getUUID();
                if (!this.targetUuids.contains(uuid)) {
                    return false;
                }
                try {
                    Level level = entity.level();
                    boolean sameSide = level != null && level.isClientSide() == this.clientScan;
                    if (sameSide) {
                        registerCloneTarget(entity);
                    }
                } catch (Throwable ignored) {
                }
                return true;
            }
            return false;
        }

        private void registerCloneTarget(Entity entity) {
            if (this.targets.contains(entity) || this.targets.size() >= 64) {
                return;
            }
            TargetInfo info = new TargetInfo(entity, entity.getId(), entity.getUUID(),
                    entity.getStringUUID(), entity instanceof Player);
            this.targets.add(entity);
            this.targetInfos.put(entity, info);
            this.targetUuids.add(info.uuid);
            this.targetUuidStrings.add(info.uuidString);
            this.targetUuidStrings.add(info.uuidDashed);
            this.targetIds.add(info.id);
            this.visited.put(entity, Boolean.TRUE);
            addLoader(entity.getClass().getClassLoader());
            logClear("发现同 UUID 实例 target=" + info.desc);
        }

        private int run(boolean announce) {
            try {
                if (announce) {
                    log("开始 target=" + (this.targets.size() == 1
                            ? this.targetDesc : "数量=" + this.targets.size() + " 首个=" + this.targetDesc)
                            + "；类枚举=" + (CLASSLOADER_CLASSES_GETTER != null ? "MethodHandle" : "不可用")
                            + "；native=" + (NativeRefs.available()
                            ? (NativeRefs.canEnumerate() ? "可用" : "仅字段读写") : "不可用")
                            + "；上限 nodes=" + this.nodeLimit + " time=" + this.maxMillis + "ms");
                    if (this.targets.stream().anyMatch(value -> this.targetInfos.get(value).player)) {
                        log("警告: 目标是玩家，网络连接/线程栈仍会强持有，服务端对象图清完也未必能回收");
                    }
                }
                for (Object value : this.targets) {
                    this.visited.put(value, Boolean.TRUE);
                    if (this.allowCascade) {
                        addLoader(value.getClass().getClassLoader());
                    }
                    collectBossEvents(value, 0);
                }
                discoverRenderCandidatesFromTarget();
                addRoots();
                this.skipClassScan = this.clientScan && !this.targetPhantom
                        && SERVER_STATIC_KEYS.containsAll(this.targetUuidStrings);
                if (this.allowCascade && !this.skipClassScan) {
                    addLoader(RemoveUtil2.class.getClassLoader());
                    addLoader(Thread.currentThread().getContextClassLoader());
                    addLoader(ClassLoader.getSystemClassLoader());
                    addLoader(Entity.class.getClassLoader());
                    addLoader(MinecraftServer.class.getClassLoader());
                    addLoader(ServerLifecycleHooks.class.getClassLoader());
                    scanNativeClasses();
                    scanPendingLoaders();
                    scanThreadClasses();
                }
                if (!this.clientScan && this.allowCascade && this.nativeScanComplete) {
                    SERVER_STATIC_KEYS.addAll(this.targetUuidStrings);
                }
                long nativeStart = System.nanoTime();
                scanHeapReferrers();
                log("native 引用扫描 用时=" + (System.nanoTime() - nativeStart) / 1_000_000L + "ms");
                if (this.nativeRefsHandled) {
                    this.queue.clear();
                    log("native 直接引用已覆盖，跳过全图 BFS");
                } else {
                    drain();
                }
                if (this.allowCascade) {
                    cascadeClear();
                }
                removeBossEvents();
                detachTargetLevelCallback();
                if (!this.clientScan) {
                    for (Object value : this.targets) {
                        TargetInfo info = this.targetInfos.get(value);
                        if (value instanceof Entity entity && (info == null || !info.player)) {
                            detachServerEntity(entity);
                        }
                    }
                }
                if (!this.clientScan && (this.allowCascade || this.target instanceof Entity)) {
                    sendClientRemoval();
                    scheduleClientClear();
                }
                if (this.clientScan) {
                    restoreClientSkyEffects();
                }
                if (announce || this.budgetHit) {
                    log("结束 target=" + (this.targets.size() == 1
                            ? this.targetDesc : "数量=" + this.targets.size())
                            + " 清除=" + this.cleared + " 替换=" + this.replaced
                            + " 节点=" + this.nodes + " 字段=" + this.fields
                            + " 静态类=" + this.staticClasses + "/" + this.loadedClasses
                            + " native类=" + this.nativeClasses + " 隐藏=" + this.hiddenClasses
                            + " 失败=" + this.failures
                            + (this.budgetHit ? " 预算耗尽(可能未清完)" : "")
                            + " 用时=" + millis() + "ms");
                    log("未覆盖: 线程栈局部变量、ThreadLocal、JNI/native、未加载类、客户端副本身份、JDK 异步任务/MethodHandle");
                }
            } catch (Throwable failure) {
                log("扫描异常 target=" + this.targetDesc + ": " + failure);
            }
            return this.cleared;
        }

        private long millis() {
            return (System.nanoTime() - this.startNanos) / 1_000_000L;
        }

        private void detachTargetLevelCallback() {
            if (ENTITY_LEVEL_CALLBACK_FIELD == null) {
                return;
            }
            for (Object value : this.targets) {
                TargetInfo info = this.targetInfos.get(value);
                if (!(value instanceof Entity entity) || (info != null && info.player)) {
                    continue;
                }
                try {
                    write(entity, ENTITY_LEVEL_CALLBACK_FIELD, EntityInLevelCallback.NULL);
                    logClear("已摘除 target levelCallback " + entity.getId());
                } catch (Throwable failure) {
                    logClear("摘除 target levelCallback 失败: " + failure);
                }
            }
        }

        private void sendClientRemoval() {
            if (this.clientScan) {
                return;
            }
            Map<ServerLevel, List<Integer>> byLevel = new HashMap<>();
            for (Object value : this.targets) {
                TargetInfo info = this.targetInfos.get(value);
                if (!(value instanceof Entity entity) || info == null || info.player) {
                    continue;
                }
                if (entity.level() instanceof ServerLevel level) {
                    List<Integer> ids = byLevel.computeIfAbsent(level,
                            ignored -> new ArrayList<>());
                    if (!ids.contains(entity.getId())) {
                        ids.add(entity.getId());
                    }
                }
            }
            for (Map.Entry<ServerLevel, List<Integer>> entry : byLevel.entrySet()) {
                ServerLevel level = entry.getKey();
                List<Integer> ids = entry.getValue();
                int[] array = new int[ids.size()];
                for (int index = 0; index < ids.size(); index++) {
                    array[index] = ids.get(index);
                }
                try {
                    ClientboundRemoveEntitiesPacket packet =
                            new ClientboundRemoveEntitiesPacket(array);
                    for (ServerPlayer player : level.players()) {
                        player.connection.send(packet);
                    }
                    log("客户端移除包已发 entityIds=" + ids
                            + " players=" + level.players().size());
                } catch (Throwable failure) {
                    log("客户端移除包发送失败: " + failure);
                }
            }
        }

        private boolean budget() {
            if (this.nodes >= this.nodeLimit) {
                return true;
            }
            return (this.nodes & 0x3FF) == 0 && millis() > this.maxMillis;
        }

        private void logClear(String message) {
            if (!this.verbose) {
                return;
            }
            if (++this.logs <= LOG_LIMIT) {
                log(message);
            } else if (this.logs == LOG_LIMIT + 1) {
                log("明细日志达到上限 " + LOG_LIMIT + "，后续省略");
            }
        }

        private void collectTargetKeys(Object target) {
            int added = 0;
            for (Class<?> type = target.getClass(); type != null && type != Object.class;
                 type = type.getSuperclass()) {
                for (Field field : fieldsOf(type)) {
                    if (Modifier.isStatic(field.getModifiers())
                            || field.getType().isPrimitive()) {
                        continue;
                    }
                    Object value;
                    try {
                        value = read(target, field);
                    } catch (Throwable ignored) {
                        continue;
                    }
                    if (value instanceof UUID uuid) {
                        if (this.targetUuids.add(uuid)) {
                            this.targetUuidStrings.add(uuid.toString());
                            this.targetUuidStrings.add(uuid.toString().replace("-", ""));
                            if (++added >= 64) {
                                return;
                            }
                        }
                    } else if (value instanceof String string && string.length() >= 32) {
                        try {
                            UUID parsed = UUID.fromString(string);
                            if (this.targetUuids.add(parsed)) {
                                this.targetUuidStrings.add(parsed.toString());
                                this.targetUuidStrings.add(parsed.toString().replace("-", ""));
                                if (++added >= 64) {
                                    return;
                                }
                            }
                        } catch (Throwable ignored) {
                        }
                    }
                }
            }
        }

        private void addLoader(ClassLoader loader) {
            while (loader != null && this.loaders.add(loader)) {
                this.pendingLoaders.add(loader);
                loader = loader.getParent();
            }
        }

        private void scanPendingLoaders() {
            while (!this.pendingLoaders.isEmpty()) {
                if (budget()) {
                    this.budgetHit = true;
                    return;
                }
                ClassLoader loader = this.pendingLoaders.poll();
                List<Class<?>> loaded = loadedClassesOf(loader);
                if (loaded == null) {
                    continue;
                }
                synchronized (loaded) {
                    for (Class<?> type : new ArrayList<>(loaded)) {
                        if (type == null) {
                            continue;
                        }
                        this.loadedClasses++;
                        if (!this.classes.add(type)) {
                            continue;
                        }
                        addLoader(type.getClassLoader());
                        scanStaticFields(type);
                        if (budget()) {
                            this.budgetHit = true;
                            return;
                        }
                    }
                }
            }
        }

        @SuppressWarnings("unchecked")
        private List<Class<?>> loadedClassesOf(ClassLoader loader) {
            if (CLASSLOADER_CLASSES_GETTER != null) {
                try {
                    Object value = CLASSLOADER_CLASSES_GETTER.invoke(loader);
                    if (value instanceof List<?> list) {
                        return (List<Class<?>>) list;
                    }
                } catch (Throwable failure) {
                    if (!this.noClassListWarned) {
                        this.noClassListWarned = true;
                        log("MethodHandle 读取 ClassLoader.classes 失败: " + failure);
                    }
                }
            }
            if (CLASSLOADER_CLASSES != null) {
                Object value = read(loader, CLASSLOADER_CLASSES);
                if (value instanceof List<?> list) {
                    return (List<Class<?>>) list;
                }
            }
            if (!this.noClassListWarned) {
                this.noClassListWarned = true;
                log("ClassLoader.classes 不可用，静态字段扫描跳过（仍会扫 server 对象图）"
                        + (CLASS_LOAD_ERROR == null ? "" : "；原因=" + CLASS_LOAD_ERROR));
            }
            return null;
        }

        /** 普通类枚举拿不到的注册表，往往在模组 daemon 线程里；先看 Runnable 宿主，再看栈，不依赖单一手段。 */
        private void scanThreadClasses() {
            for (Thread thread : allThreads()) {
                try {
                    Object runnable = threadRunnable(thread);
                    Class<?> host = runnableHost(runnable);
                    if (host == null && thread.getClass() != Thread.class
                            && !isPlatformName(thread.getClass().getName())) {
                        host = thread.getClass();
                    }
                    if (host != null && !isPlatformName(host.getName())) {
                        addLoader(host.getClassLoader());
                        scanPackageClasses(host);
                    }
                    if (runnable != null) {
                        addLoader(runnable.getClass().getClassLoader());
                        if (!deepScanObject(runnable, 2)) {
                            enqueue(runnable);
                        }
                    }
                    Class<?> threadType = thread.getClass();
                    if (threadType != Thread.class && !isPlatformName(threadType.getName())) {
                        scanInstanceFields(thread, threadType);
                    }
                } catch (Throwable ignored) {
                }
            }
            try {
                Map<Thread, StackTraceElement[]> traces = Thread.getAllStackTraces();
                for (Map.Entry<Thread, StackTraceElement[]> entry : traces.entrySet()) {
                    ClassLoader loader = entry.getKey().getContextClassLoader();
                    for (StackTraceElement frame : entry.getValue()) {
                        String name = frame.getClassName();
                        if (name == null || isPlatformName(name)) {
                            continue;
                        }
                        Class<?> seed = tryLoadClass(name, loader);
                        if (seed == null) {
                            continue;
                        }
                        addLoader(seed.getClassLoader());
                        scanPackageClasses(seed);
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        private static List<Thread> allThreads() {
            List<Thread> threads = new ArrayList<>();
            try {
                ThreadGroup root = Thread.currentThread().getThreadGroup();
                while (root != null && root.getParent() != null) {
                    root = root.getParent();
                }
                if (root != null) {
                    Thread[] array = new Thread[root.activeCount() * 2 + 32];
                    int count = root.enumerate(array, true);
                    for (int index = 0; index < count; index++) {
                        if (array[index] != null) {
                            threads.add(array[index]);
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
            if (threads.isEmpty()) {
                try {
                    threads.addAll(Thread.getAllStackTraces().keySet());
                } catch (Throwable ignored) {
                }
            }
            if (!threads.contains(Thread.currentThread())) {
                threads.add(Thread.currentThread());
            }
            return threads;
        }

        private static Object threadRunnable(Thread thread) {
            for (Class<?> type = thread.getClass(); type != null && type != Object.class;
                 type = type.getSuperclass()) {
                for (Field field : fieldsOf(type)) {
                    if (Modifier.isStatic(field.getModifiers())
                            || !Runnable.class.isAssignableFrom(field.getType())) {
                        continue;
                    }
                    Object value = read(thread, field);
                    if (value instanceof Runnable) {
                        return value;
                    }
                }
                if (type == Thread.class) {
                    break;
                }
            }
            return null;
        }

        private static Class<?> runnableHost(Object runnable) {
            if (runnable == null) {
                return null;
            }
            Class<?> type = runnable.getClass();
            try {
                Class<?> nest = type.getNestHost();
                if (nest != null && nest != type && !isPlatformName(nest.getName())) {
                    return nest;
                }
            } catch (Throwable ignored) {
            }
            Class<?> enclosing = type.getEnclosingClass();
            if (enclosing != null && !isPlatformName(enclosing.getName())) {
                return enclosing;
            }
            String name = type.getName();
            int lambda = name.indexOf("$$Lambda$");
            if (lambda > 0) {
                try {
                    return Class.forName(name.substring(0, lambda), false, type.getClassLoader());
                } catch (Throwable ignored) {
                }
            }
            return isPlatformName(name) ? null : type;
        }

        private void scanPackageClasses(Class<?> seed) {
            List<Class<?>> loaded = loadedClassesOf(seed.getClassLoader());
            if (loaded == null) {
                if (this.classes.add(seed)) {
                    this.loadedClasses++;
                    scanStaticFields(seed);
                }
                return;
            }
            List<Class<?>> snapshot;
            synchronized (loaded) {
                snapshot = new ArrayList<>(loaded);
            }
            String root = packageRoot(seed.getName().replace('.', '/'));
            for (Class<?> type : snapshot) {
                String name = type.getName().replace('.', '/');
                if (!name.startsWith(root + "/")) {
                    continue;
                }
                if (this.classes.add(type)) {
                    this.loadedClasses++;
                    scanStaticFields(type);
                }
            }
        }

        private static String packageRoot(String internalName) {
            String[] parts = internalName.split("/");
            int count = Math.min(3, Math.max(1, parts.length - 1));
            StringBuilder builder = new StringBuilder();
            for (int index = 0; index < count; index++) {
                if (index > 0) {
                    builder.append('/');
                }
                builder.append(parts[index]);
            }
            return builder.toString();
        }

        private static Class<?> tryLoadClass(String name, ClassLoader loader) {
            ClassLoader[] candidates = {loader, Thread.currentThread().getContextClassLoader(),
                    RemoveUtil2.class.getClassLoader()};
            for (ClassLoader candidate : candidates) {
                if (candidate == null) {
                    continue;
                }
                try {
                    return Class.forName(name, false, candidate);
                } catch (Throwable ignored) {
                }
            }
            return null;
        }

        private void scanStaticFields(Class<?> type) {
            scanStaticFields(type, false, false);
        }

        private void scanStaticFields(Class<?> type, boolean deep) {
            scanStaticFields(type, deep, false);
        }

        private void scanStaticFields(Class<?> type, boolean deep, boolean forceNative) {
            scanStaticFields(type, fieldsOf(type), deep, forceNative);
        }

        private void scanStaticFields(Class<?> type, Field[] fields, boolean deep,
                                      boolean forceNative) {
            if (isRealPlatformClass(type)) {
                return;
            }
            this.staticClasses++;
            Field[] refs = refFields(type, fields, true);
            if (refs.length == 0) {
                return;
            }
            this.fields += refs.length;
            for (Field field : refs) {
                Object value = forceNative ? readStaticForced(type, field) : read(type, field);
                FieldRef ref = new FieldRef(type, field);
                if (value instanceof ShieldMap<?, ?> || value instanceof ShieldSet<?>
                        || value instanceof ShieldList<?>) {
                    value = restoreShieldValue(ref, value);
                }
                processValue(ref, value, deep);
            }
        }

        private Object restoreShieldValue(FieldRef ref, Object value) {
            if (!sameRoot(ref.field.getDeclaringClass())) {
                return value;
            }
            Class<?> fieldType = ref.field.getType();
            Object replacement = null;
            if (value instanceof ShieldMap<?, ?>) {
                if (fieldType.isAssignableFrom(ConcurrentHashMap.class)) {
                    replacement = new ConcurrentHashMap<>();
                } else if (fieldType.isAssignableFrom(LinkedHashMap.class)) {
                    replacement = new LinkedHashMap<>();
                }
            } else if (value instanceof ShieldSet<?>) {
                Set<Object> synchronizedSet =
                        Collections.synchronizedSet(new LinkedHashSet<>());
                if (fieldType.isAssignableFrom(synchronizedSet.getClass())) {
                    replacement = synchronizedSet;
                } else if (fieldType.isAssignableFrom(LinkedHashSet.class)) {
                    replacement = new LinkedHashSet<>();
                }
            } else if (value instanceof ShieldList<?>) {
                if (fieldType.isAssignableFrom(ArrayList.class)) {
                    replacement = new ArrayList<>();
                }
            }
            if (replacement != null && ref.replace(replacement)) {
                this.replaced++;
                logClear("恢复模组容器 " + ref.where());
                return replacement;
            }
            return value;
        }

        private Object readStaticForced(Class<?> type, Field field) {
            if (NativeRefs.available()) {
                Object value = NativeRefs.read(type, field);
                if (value != null) {
                    return value;
                }
            }
            return read(type, field);
        }

        private void scanNativeClasses() {
            Class<?>[] all = NativeRefs.loadedStaticClasses();
            if (all == null) {
                logClear("native 类枚举不可用（隐藏类/私有加载器未覆盖）");
                return;
            }
            boolean targetListed = false;
            for (Class<?> type : all) {
                if (type == null) {
                    continue;
                }
                for (Object value : this.targets) {
                    if (type == value.getClass()) {
                        targetListed = true;
                        break;
                    }
                }
                if (targetListed) {
                    break;
                }
            }
            if (this.verbose) {
                log("native 目标类在枚举中=" + targetListed + " 隐藏="
                        + this.target.getClass().isHidden());
            }
            scanTargetPackages(all);
            int candidates = 0;
            for (Class<?> type : all) {
                if (type == null || type.isPrimitive() || type.isArray()) {
                    continue;
                }
                boolean hidden = type.isHidden();
                if (!hidden && isRealPlatformClass(type)) {
                    continue;
                }
                if (hidden) {
                    boolean hasStaticRef = false;
                    for (Field field : fieldsOf(type)) {
                        if (Modifier.isStatic(field.getModifiers())
                                && !field.getType().isPrimitive()) {
                            hasStaticRef = true;
                            break;
                        }
                    }
                    if (!hasStaticRef) {
                        continue;
                    }
                }
                if (isMcPlatformName(type.getName()) && !isRealPlatformClass(type)) {
                    this.fakePlatformClasses++;
                }
                candidates++;
                if (!this.classes.add(type)) {
                    continue;
                }
                this.nativeClasses++;
                if (hidden) {
                    this.hiddenClasses++;
                }
                try {
                    scanStaticFields(type, true);
                } catch (Throwable failure) {
                    this.failures++;
                    logClear("native 静态扫描异常 " + type.getName() + ": " + failure);
                }
                if (budget()) {
                    this.budgetHit = true;
                    return;
                }
            }
            this.nativeScanComplete = true;
            logClear("native 类枚举 总数=" + all.length + " 候选=" + candidates
                    + " 新扫=" + this.nativeClasses + " 隐藏=" + this.hiddenClasses
                    + " 伪原版=" + this.fakePlatformClasses);
        }

        /** 目标实体所在包根优先深扫：注册表通常和实体同域，且实例字段里的表靠普通 BFS 容易被预算截断。 */
        private void scanTargetPackages(Class<?>[] all) {
            Set<String> roots = new HashSet<>();
            for (Object value : this.targets) {
                String internal = value.getClass().getName().replace('.', '/');
                String root = packageRoot(internal);
                if (!root.isEmpty()) {
                    roots.add(root);
                }
            }
            if (roots.isEmpty()) {
                return;
            }
            int scanned = 0;
            List<Class<?>> candidates = new ArrayList<>();
            for (Class<?> type : all) {
                if (type == null || type.isPrimitive() || type.isArray()) {
                    continue;
                }
                String name = type.getName();
                String internal = name.replace('.', '/');
                boolean sameRoot = false;
                for (String root : roots) {
                    if (internal.startsWith(root + "/")) {
                        sameRoot = true;
                        break;
                    }
                }
                if (!sameRoot || isRealPlatformClass(type)) {
                    continue;
                }
                candidates.add(type);
            }
            IdentityHashMap<Class<?>, Field[]> fieldsByClass = new IdentityHashMap<>();
            for (Class<?> type : candidates) {
                fieldsByClass.put(type, fieldsForced(type));
            }
            candidates.sort((first, second) ->
                    Integer.compare(fieldsByClass.get(second).length,
                            fieldsByClass.get(first).length));
            for (Class<?> type : candidates) {
                String name = type.getName();
                Field[] fields = fieldsByClass.get(type);
                this.classes.add(type);
                // detailed same-package field dumps are diagnostic only; disabled for performance
                try {
                    scanStaticFields(type, fields, true, true);
                } catch (Throwable failure) {
                    this.failures++;
                    logClear("同域静态扫描异常 " + name + ": " + failure);
                }
                scanned++;
            }
            if (this.verbose) {
                log("目标同域类扫描 数量=" + scanned);
            }
        }

        private void addRoots() {
            if (this.clientScan) {
                addClientRoots();
                return;
            }
            try {
                MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
                if (server != null) {
                    enqueue(server);
                    enqueue(server.getPlayerList());
                    for (ServerLevel level : server.getAllLevels()) {
                        enqueue(level);
                    }
                    try {
                        enqueue(server.overworld().getDataStorage());
                    } catch (Throwable ignored) {
                    }
                }
            } catch (Throwable failure) {
                logClear("server 根不可用: " + failure);
            }
            try {
                enqueue(MinecraftForge.EVENT_BUS);
            } catch (Throwable ignored) {
            }
        }

        private void addClientRoots() {
            try {
                Class<?> mcClass = Class.forName("net.minecraft.client.Minecraft");
                Object minecraft = findMinecraftInstance(mcClass);
                if (minecraft == null) {
                    return;
                }
                Object level = findMinecraftLevel(mcClass, minecraft);
                if (level != null) {
                    enqueue(level);
                }
            } catch (Throwable failure) {
                logClear("客户端根不可用: " + failure);
            }
        }

        private static void detachClientEntity(Entity entity) {
            if (!(entity.level() instanceof ClientLevel level)) {
                return;
            }
            try {
                TransientEntitySectionManager<Entity> manager = level.entityStorage;
                EntitySection<Entity> section = manager.sectionStorage.getSection(
                        SectionPos.asLong(entity.blockPosition()));
                if (section != null) {
                    removeEntityFromSectionLists(section.storage, entity);
                }
                for (EntitySection<Entity> candidate : manager.sectionStorage.sections.values()) {
                    removeEntityFromSectionLists(candidate.storage, entity);
                }
                EntityTickList ticking = level.tickingEntities;
                ticking.active.remove(entity.getId());
                ticking.passive.remove(entity.getId());
                manager.entityStorage.byId.remove(entity.getId());
                manager.entityStorage.byUuid.remove(entity.getUUID());
                if (entity.isMultipartEntity()) {
                    for (var part : entity.getParts()) {
                        if (part != null) {
                            level.partEntities.remove(part.getId());
                        }
                    }
                }
                entity.levelCallback = EntityInLevelCallback.NULL;
            } catch (Throwable failure) {
                log("客户端摘除失败 " + entity.getClass().getName() + ": " + failure);
            }
        }

        private static void removeEntityFromSectionLists(ClassInstanceMultiMap<Entity> storage,
                                                          Entity entity) {
            for (List<Entity> list : storage.byClass.values()) {
                list.removeIf(candidate -> candidate == entity);
            }
        }

        private void scheduleClientClear() {
            List<UUID> uuids = new ArrayList<>(this.targetUuids);
            if (uuids.isEmpty()) {
                return;
            }
            try {
                Class<?> mcClass = Class.forName("net.minecraft.client.Minecraft");
                Object minecraft = findMinecraftInstance(mcClass);
                if (minecraft == null) {
                    return;
                }
                Object level = findMinecraftLevel(mcClass, minecraft);
                if (level == null) {
                    return;
                }
                boolean queued = executeOnClient(mcClass, minecraft, (Runnable) () -> {
                    try {
                        List<TargetInfo> found = new ArrayList<>();
                        for (UUID uuid : uuids) {
                            Entity clientEntity = findClientEntity(level, uuid);
                            if (clientEntity != null) {
                                found.add(new TargetInfo(clientEntity, clientEntity.getId(),
                                        clientEntity.getUUID(), clientEntity.getStringUUID(), false));
                            }
                        }
                        if (found.isEmpty()) {
                            try {
                                List<TargetInfo> staticTargets = new ArrayList<>(this.targetInfos.values());
                                if (!staticTargets.isEmpty()) {
                                    Scan fallbackScan = new Scan(staticTargets, false, true, false);
                                    fallbackScan.skipClassScan = false;
                                    int staticRemoved = fallbackScan.run(false);
                                    log("客户端静态 UUID 清理 清除=" + staticRemoved);
                                }
                            } catch (Throwable failure) {
                                log("客户端静态 UUID 清理失败: " + failure);
                            }
                            restoreClientSkyEffects();
                            try {
                                net.minecraft.client.Minecraft.getInstance().gui.getBossOverlay().reset();
                            } catch (Throwable ignored) {
                            }
                            log("客户端未找到对应实体 uuids=" + uuids);
                            return;
                        }
                        for (TargetInfo info : found) {
                            if (info.target instanceof Entity entity) {
                                detachClientEntity(entity);
                            }
                        }
                        Scan clientCleanup = new Scan(found, false, true, true);
                        clientCleanup.skipClassScan = false;
                        int removed = clientCleanup.run(false);
                        for (TargetInfo info : found) {
                            if (info.target instanceof Entity entity) {
                                detachClientEntity(entity);
                            }
                        }
                        try {
                            net.minecraft.client.Minecraft.getInstance().gui.getBossOverlay().reset();
                        } catch (Throwable ignored) {
                        }
                        log("客户端清引用完成 数量=" + found.size() + " 清除=" + removed);
                    } catch (Throwable failure) {
                        log("客户端清引用失败: " + failure);
                    }
                });
                if (queued) {
                    log("客户端清引用任务已排队 数量=" + uuids.size());
                }
            } catch (Throwable failure) {
                log("客户端清引用调度失败: " + failure);
            }
        }

        private static boolean executeOnClient(Class<?> type, Object minecraft, Runnable task) {
            for (Class<?> current = type; current != null && current != Object.class;
                 current = current.getSuperclass()) {
                for (Method method : current.getDeclaredMethods()) {
                    if (method.getParameterCount() == 1
                            && method.getParameterTypes()[0] == Runnable.class
                            && method.getReturnType() == void.class) {
                        try {
                            method.setAccessible(true);
                            method.invoke(minecraft, task);
                            return true;
                        } catch (Throwable ignored) {
                        }
                    }
                }
            }
            return false;
        }

        private static Object findMinecraftInstance(Class<?> mcClass) {
            for (Method method : mcClass.getMethods()) {
                if (!Modifier.isStatic(method.getModifiers()) || method.getParameterCount() != 0
                        || !mcClass.isAssignableFrom(method.getReturnType())) {
                    continue;
                }
                try {
                    method.setAccessible(true);
                    Object value = method.invoke(null);
                    if (value != null) {
                        return value;
                    }
                } catch (Throwable ignored) {
                }
            }
            return null;
        }

        private static Object findMinecraftLevel(Class<?> mcClass, Object minecraft) {
            for (Field field : fieldsOf(mcClass)) {
                if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) {
                    continue;
                }
                if (field.getType().getName().equals("net.minecraft.client.multiplayer.ClientLevel")) {
                    return read(minecraft, field);
                }
            }
            return null;
        }

        private static Entity findClientEntity(Object level, UUID uuid) {
            try {
                Method getterMethod = null;
                for (Class<?> type = level.getClass(); type != null && type != Object.class;
                     type = type.getSuperclass()) {
                    for (Method method : type.getDeclaredMethods()) {
                        if (method.getParameterCount() == 0
                                && LevelEntityGetter.class.isAssignableFrom(method.getReturnType())) {
                            getterMethod = method;
                            break;
                        }
                    }
                    if (getterMethod != null) {
                        break;
                    }
                }
                if (getterMethod == null) {
                    return null;
                }
                getterMethod.setAccessible(true);
                Object getter = getterMethod.invoke(level);
                if (getter instanceof LevelEntityGetter<?> entities) {
                    for (Object value : entities.getAll()) {
                        if (value instanceof Entity entity && uuid.equals(entity.getUUID())) {
                            return entity;
                        }
                    }
                }
            } catch (Throwable failure) {
                log("客户端实体查找失败: " + failure);
            }
            return null;
        }

        private void drain() {
            while (true) {
                while (!this.queue.isEmpty()) {
                    if (budget()) {
                        this.budgetHit = true;
                        return;
                    }
                    Object object = this.queue.poll();
                    this.nodes++;
                    try {
                        visit(object);
                    } catch (Throwable failure) {
                        this.failures++;
                        logClear("扫描异常 " + cls(object) + ": " + failure);
                    }
                }
                if (this.pendingLoaders.isEmpty() || !this.allowCascade || this.skipClassScan) {
                    return;
                }
                scanPendingLoaders();
                if (budget()) {
                    this.budgetHit = true;
                    return;
                }
            }
        }

        private boolean skipHolder(Class<?> type) {
            if (!isSkippableHolder(type)) {
                return false;
            }
            return !(this.clientScan && type.getName().startsWith("net.minecraft.client."));
        }

        private void enqueue(Object value) {
            if (value == null || isTargetEntity(value)) {
                return;
            }
            Class<?> type = value.getClass();
            if (skip(type)) {
                return;
            }
            if (this.visited.put(value, Boolean.TRUE) == null) {
                this.queue.add(value);
            }
        }

        private void visit(Object object) {
            if (object == null || isTargetEntity(object) || this.deepScanned.contains(object)) {
                return;
            }
            Class<?> type = object.getClass();
            if (isSpecialContainer(object)) {
                cleanContainer(object, null, 0);
                return;
            }
            if (object instanceof BossEvent event) {
                this.bossEvents.add(event);
                return;
            }
            if (object instanceof SavedData data) {
                resetSavedData(data);
            }
            if (skip(type)) {
                return;
            }
            addLoader(type.getClassLoader());
            scanInstanceFields(object, type);
        }

        private void scanInstanceFields(Object holder, Class<?> type) {
            boolean uuidCandidate = false;
            for (Class<?> current = type; current != null && current != Object.class;
                 current = current.getSuperclass()) {
                if (skip(current)) {
                    break;
                }
                Field[] refs = refFields(current, fieldsFor(current), false);
                this.fields += refs.length;
                for (Field field : refs) {
                    Object value = read(holder, field);
                    if (field.getType() == UUID.class && value instanceof UUID uuid
                            && this.targetUuids.contains(uuid)) {
                        uuidCandidate = true;
                    }
                    processValue(new FieldRef(holder, field), value);
                }
            }
            if (uuidCandidate && this.allowCascade && !(holder instanceof Entity)
                    && !isSpecialContainer(holder)
                    && !isPlatformName(holder.getClass().getName())
                    && this.cascadeCandidates.add(holder)) {
                logClear("渲染实体候选(UUID) " + holder.getClass().getName());
                collectBossEvents(holder, 0);
            }
        }

        private Field[] fieldsFor(Class<?> type) {
            Field[] cached = this.fieldCache.get(type);
            if (cached != null
                    && (cached.length > 0 || !RESTORED_FIELDS.containsKey(type))) {
                return cached;
            }
            cached = fieldsOf(type);
            this.fieldCache.put(type, cached);
            return cached;
        }

        private Field[] refFields(Class<?> type, Field[] fields, boolean statics) {
            IdentityHashMap<Class<?>, Field[]> cache =
                    statics ? this.staticRefCache : this.instanceRefCache;
            Field[] cached = cache.get(type);
            if (cached != null && (cached.length > 0 || fields.length == 0)) {
                return cached;
            }
            int count = 0;
            for (Field field : fields) {
                if (Modifier.isStatic(field.getModifiers()) == statics
                        && !field.getType().isPrimitive()) {
                    count++;
                }
            }
            Field[] refs = new Field[count];
            int index = 0;
            for (Field field : fields) {
                if (Modifier.isStatic(field.getModifiers()) == statics
                        && !field.getType().isPrimitive()) {
                    refs[index++] = field;
                }
            }
            cache.put(type, refs);
            return refs;
        }

        private boolean skip(Class<?> type) {
            Boolean cached = this.skipCache.get(type);
            if (cached == null) {
                cached = skipHolder(type);
                this.skipCache.put(type, cached);
            }
            return cached;
        }

        private boolean sameRoot(Class<?> type) {
            if (this.roots.isEmpty()) {
                return false;
            }
            String internal = type.getName().replace('.', '/');
            for (String root : this.roots) {
                if (internal.startsWith(root + "/")) {
                    return true;
                }
            }
            return false;
        }

        private boolean isSameRootPhantom(Object value) {
            if (!(value instanceof Entity entity) || !sameRoot(entity.getClass())
                    || ENTITY_LEVEL_CALLBACK_FIELD == null) {
                return false;
            }
            try {
                return read(entity, ENTITY_LEVEL_CALLBACK_FIELD) == EntityInLevelCallback.NULL;
            } catch (Throwable ignored) {
                return false;
            }
        }

        private void resetManagerState(Class<?> type) {
            if (!sameRoot(type) || !this.managerReset.add(type)) {
                return;
            }
            for (Field field : fieldsFor(type)) {
                if (!Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                try {
                    if (field.getType() == boolean.class) {
                        writeBoolean(type, field, false);
                    } else if (!field.getType().isPrimitive()) {
                        Object value = read(type, field);
                        if (value != null && new FieldRef(type, field).replace(null)) {
                            this.cleared++;
                            logClear("模组管理状态 " + type.getName() + "#" + field.getName());
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
        }

        private void resetSavedData(SavedData data) {
            if (!sameRoot(data.getClass()) || !this.savedDataReset.add(data)) {
                return;
            }
            boolean changed = false;
            for (Class<?> current = data.getClass(); current != null && current != Object.class;
                 current = current.getSuperclass()) {
                if (isPlatformName(current.getName()) && !current.isHidden()) {
                    break;
                }
                for (Field field : fieldsFor(current)) {
                    if (Modifier.isStatic(field.getModifiers())
                            || field.getType() != boolean.class) {
                        continue;
                    }
                    if (writeBoolean(data, field, false)) {
                        changed = true;
                        this.cleared++;
                        logClear("模组 SavedData 关闭 "
                                + data.getClass().getName() + "#" + field.getName());
                    }
                }
            }
            if (changed) {
                try {
                    data.setDirty();
                } catch (Throwable ignored) {
                }
            }
        }

        private boolean writeBoolean(Object holder, Field field, boolean value) {
            boolean isStatic = Modifier.isStatic(field.getModifiers());
            try {
                field.setAccessible(true);
                field.setBoolean(isStatic ? null : holder, value);
                return true;
            } catch (Throwable ignored) {
                return false;
            }
        }

        private void scanHeapReferrers() {
            Object[] referrers;
            try {
                referrers = NativeRefs.findReferrers(this.targets.toArray());
            } catch (Throwable failure) {
                logClear("native 反向引用异常: " + failure);
                return;
            }
            if (referrers == null) {
                if (this.allowCascade) {
                    log("native 反向引用不可用");
                } else {
                    logClear("native 反向引用不可用");
                }
                return;
            }
            int handled = 0;
            for (Object referrer : referrers) {
                if (referrer == null || isAnyTarget(referrer) || referrer.getClass().isArray()
                        || isOwnedAiComponent(referrer) || isPlatformTrackingComponent(referrer)) {
                    continue;
                }
                try {
                    if (referrer instanceof Class<?> type) {
                        if (isHostClass(type) || isMcPlatformClass(type)) {
                            continue;
                        }
                        clearStaticDirect(type);
                        handled++;
                        continue;
                    }
                    Class<?> type = referrer.getClass();
                    if (isHostClass(type) || isMcPlatformClass(type)) {
                        continue;
                    }
                    if (!isRealPlatformClass(type)) {
                        clearDirectFields(referrer);
                        deepScanObject(referrer, 2);
                        handled++;
                    } else if (referrer instanceof Reference<?>) {
                        clearDirectFields(referrer);
                        handled++;
                    }
                } catch (Throwable failure) {
                    this.failures++;
                    logClear("native 持有者处理失败 " + cls(referrer) + ": " + failure);
                }
            }
            if (handled > 0) {
                this.nativeRefsHandled = true;
                if (this.nodes == 0) {
                    this.nodeLimit = Math.min(this.nodeLimit, HEAP_NODE_LIMIT);
                }
            }
            String summary = "native 反向引用 数量=" + referrers.length + " 处理=" + handled
                    + " 节点上限=" + this.nodeLimit + " 时间上限=" + this.maxMillis + "ms";
            if (this.allowCascade) {
                log(summary);
            } else {
                logClear(summary);
            }
        }

        private void clearStaticDirect(Class<?> type) {
            for (Field field : fieldsForced(type)) {
                if (!Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) {
                    continue;
                }
                Object value = read(type, field);
                if (isTargetEntity(value)
                        && new FieldRef(type, field).replace(null)) {
                    this.cleared++;
                    logClear("native 静态引用 " + type.getName() + "#" + field.getName());
                }
            }
        }

        private void clearDirectFields(Object holder) {
            if (isOwnedAiComponent(holder) || isPlatformTrackingComponent(holder)) {
                return;
            }
            neutralizeFactoryState(holder);
            for (Class<?> current = holder.getClass(); current != null && current != Object.class;
                 current = current.getSuperclass()) {
                if (isMcPlatformClass(current)) {
                    break;
                }
                for (Field field : fieldsFor(current)) {
                    if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) {
                        continue;
                    }
                    Object value = read(holder, field);
                    if (isTargetEntity(value)) {
                        if (!this.clientScan && isClientSideEntity(value)) {
                            continue;
                        }
                        if (new FieldRef(holder, field).replace(null)) {
                            this.cleared++;
                            logClear("native 引用 " + holder.getClass().getName()
                                    + "#" + field.getName());
                        } else {
                            this.failures++;
                        }
                    } else if (value != null && isSpecialContainer(value)
                            && holdsRef(value, 1)) {
                        cleanContainer(value, null, 0);
                    }
                }
            }
        }

        private void neutralizeFactoryState(Object holder) {
            if (holder == null || isAnyTarget(holder) || isOwnedAiComponent(holder)
                    || isPlatformTrackingComponent(holder)) {
                return;
            }
            for (Class<?> current = holder.getClass(); current != null && current != Object.class;
                 current = current.getSuperclass()) {
                if (isPlatformTrackingComponent(current)) {
                    break;
                }
                for (Field field : fieldsOf(current)) {
                    if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) {
                        continue;
                    }
                    if (!isSpawnStateType(field.getType())) {
                        continue;
                    }
                    if (!this.clientScan
                            && !ServerLevel.class.isAssignableFrom(field.getType())) {
                        continue;
                    }
                    try {
                        if (read(holder, field) != null) {
                            write(holder, field, null);
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }
        }

        private void processValue(Ref ref, Object value) {
            processValue(ref, value, false);
        }

        private void processValue(Ref ref, Object value, boolean deep) {
            if (value == null) {
                return;
            }
            if (isTargetEntity(value)) {
                if (!this.clientScan && isClientSideEntity(value)) {
                    return;
                }
                TargetInfo info = this.targetInfos.get(value);
                if (this.allowCascade && ref instanceof FieldRef fieldRef) {
                    considerCascade(fieldRef.holder, fieldRef.field, value);
                }
                if (ref instanceof FieldRef fieldRef
                        && Modifier.isStatic(fieldRef.field.getModifiers())
                        && isSameRootPhantom(value)) {
                    resetManagerState(fieldRef.field.getDeclaringClass());
                }
                if (ref instanceof FieldRef fieldRef) {
                    neutralizeFactoryState(fieldRef.holder);
                }
                if (ref.replace(null)) {
                    this.cleared++;
                    logClear("直接引用 " + ref.where()
                            + (info == null ? "" : " target=" + info.desc));
                } else {
                    this.failures++;
                    logClear("置空失败 " + ref.where());
                }
                return;
            }
            if (ref.modOwned() && isSameRootPhantom(value)) {
                if (ref instanceof FieldRef fieldRef
                        && Modifier.isStatic(fieldRef.field.getModifiers())) {
                    resetManagerState(fieldRef.field.getDeclaringClass());
                }
                if (ref.replace(null)) {
                    this.cleared++;
                    logClear("同域幻象引用 " + ref.where());
                } else {
                    this.failures++;
                    logClear("幻象置空失败 " + ref.where());
                }
                return;
            }
            if (isSpecialContainer(value)) {
                cleanContainer(value, ref, 0);
                return;
            }
            if (isTargetKey(value)) {
                return;
            }
            if (!deep || !deepScanObject(value, 2)) {
                enqueue(value);
            }
        }

        private void considerCascade(Object holder, Field source, Object value) {
            if (holder == null || matchesTarget(holder) || holder instanceof Entity
                    || isSpecialContainer(holder)
                    || isPlatformName(holder.getClass().getName())
                    || !hasRenderShape(holder)
                    || !this.cascadeCandidates.add(holder)) {
                return;
            }
            logClear("渲染实体候选 " + holder.getClass().getName() + " <- " + source.getName());
            collectBossEvents(holder, 0);
        }

        private void collectBossEvents(Object holder, int depth) {
            if (holder == null || depth > 2) {
                return;
            }
            if (holder instanceof BossEvent event) {
                this.bossEvents.add(event);
                return;
            }
            for (Class<?> type = holder.getClass(); type != null && type != Object.class;
                 type = type.getSuperclass()) {
                if (isPlatformName(type.getName())) {
                    break;
                }
                for (Field field : fieldsOf(type)) {
                    if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) {
                        continue;
                    }
                    Object value = read(holder, field);
                    if (value instanceof BossEvent event) {
                        this.bossEvents.add(event);
                    } else if (depth < 2 && value != null && !(value instanceof Entity)
                            && !isSpecialContainer(value)
                            && !isPlatformName(value.getClass().getName())
                            && !matchesTarget(value)) {
                        collectBossEvents(value, depth + 1);
                    }
                }
                Class<?> parent = type.getSuperclass();
                if (parent == null || isPlatformName(parent.getName())) {
                    break;
                }
            }
        }

        private void removeBossEvents() {
            if (this.clientScan || this.bossEvents.isEmpty()) {
                return;
            }
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            List<ServerPlayer> players = server == null
                    ? Collections.emptyList() : server.getPlayerList().getPlayers();
            for (BossEvent event : new ArrayList<>(this.bossEvents)) {
                try {
                    ClientboundBossEventPacket packet =
                            ClientboundBossEventPacket.createRemovePacket(event.getId());
                    for (ServerPlayer player : players) {
                        player.connection.send(packet);
                    }
                    log("已移除 bossbar " + event.getId());
                } catch (Throwable failure) {
                    log("bossbar 移除失败: " + failure);
                }
            }
            this.bossEvents.clear();
        }

        private boolean hasRenderShape(Object holder) {
            for (Class<?> type = holder.getClass(); type != null && type != Object.class;
                 type = type.getSuperclass()) {
                if (isPlatformName(type.getName())) {
                    break;
                }
                for (Field field : fieldsOf(type)) {
                    if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) {
                        continue;
                    }
                    if (field.getType() == UUID.class || Level.class.isAssignableFrom(field.getType())) {
                        return true;
                    }
                }
            }
            return false;
        }

        private void discoverRenderCandidatesFromTarget() {
            if (!this.allowCascade) {
                return;
            }
            int checked = 0;
            for (Object targetValue : this.targets) {
                if (!(targetValue instanceof Entity entity)) {
                    continue;
                }
                for (Class<?> type = entity.getClass(); type != null && type != Object.class;
                     type = type.getSuperclass()) {
                    if (isPlatformName(type.getName())) {
                        break;
                    }
                    for (Field field : fieldsOf(type)) {
                        if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) {
                            continue;
                        }
                        if (++checked > 512) {
                            return;
                        }
                        Object value = read(entity, field);
                        if (value == null || value == entity || value instanceof Entity
                                || isSpecialContainer(value)
                                || isPlatformName(value.getClass().getName())) {
                            continue;
                        }
                        if (hasDirectRef(value, entity)) {
                            considerCascade(value, field, entity);
                        }
                    }
                    Class<?> parent = type.getSuperclass();
                    if (parent == null || isPlatformName(parent.getName())) {
                        break;
                    }
                }
            }
        }

        private static boolean hasDirectRef(Object holder, Object target) {
            int checked = 0;
            for (Class<?> type = holder.getClass(); type != null && type != Object.class;
                 type = type.getSuperclass()) {
                if (isPlatformName(type.getName())) {
                    break;
                }
                for (Field field : fieldsOf(type)) {
                    if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) {
                        continue;
                    }
                    if (++checked > 128) {
                        return false;
                    }
                    if (read(holder, field) == target) {
                        return true;
                    }
                }
                Class<?> parent = type.getSuperclass();
                if (parent == null || isPlatformName(parent.getName())) {
                    break;
                }
            }
            return false;
        }

        private static UUID findUuid(Object holder) {
            for (Class<?> type = holder.getClass(); type != null && type != Object.class;
                 type = type.getSuperclass()) {
                if (isPlatformName(type.getName())) {
                    break;
                }
                for (Field field : fieldsOf(type)) {
                    if (Modifier.isStatic(field.getModifiers()) || field.getType() != UUID.class) {
                        continue;
                    }
                    Object value = read(holder, field);
                    if (value instanceof UUID uuid) {
                        return uuid;
                    }
                }
                Class<?> parent = type.getSuperclass();
                if (parent == null || isPlatformName(parent.getName())) {
                    break;
                }
            }
            return null;
        }

        private void cascadeClear() {
            if (this.cascadeCandidates.isEmpty()) {
                return;
            }
            int index = 0;
            int limit = Math.min(4, this.cascadeCandidates.size());
            for (Object candidate : new ArrayList<>(this.cascadeCandidates)) {
                if (index++ >= limit || millis() > this.maxMillis) {
                    break;
                }
                UUID uuid = findUuid(candidate);
                if (uuid == null) {
                    uuid = this.targetUuid;
                }
                log("级联清除渲染实体 " + candidate.getClass().getName() + " uuid=" + uuid);
                Scan nested = new Scan(candidate, 0, uuid, uuid.toString(),
                        false, false, this.clientScan, false);
                nested.nodeLimit = Math.min(nested.nodeLimit, CASCADE_NODE_LIMIT);
                nested.maxMillis = Math.min(nested.maxMillis, CASCADE_MAX_MILLIS);
                int removed = nested.run(false);
                log("级联清除渲染实体完成 " + candidate.getClass().getName()
                        + " 清除=" + removed);
            }
        }

        private void cleanContainer(Object value, Ref ref, int depth) {
            if (value == null) {
                return;
            }
            if (depth > MAX_CONTAINER_DEPTH) {
                enqueue(value);
                return;
            }
            if (!this.cleaning.add(value)) {
                return;
            }
            try {
                if (value instanceof Map<?, ?> map) {
                    cleanMap(asObjectMap(map), ref, depth);
                } else if (isMapLike(value)) {
                    cleanMapLike(value, depth);
                } else if (value instanceof Collection<?> collection) {
                    cleanCollection(asObjectCollection(collection), ref, depth);
                } else if (value.getClass().isArray()) {
                    cleanArray(value, ref, depth);
                } else if (value instanceof Optional<?> optional) {
                    cleanOptional(asObjectOptional(optional), ref, depth);
                } else if (value instanceof AtomicReference<?> atomic) {
                    cleanAtomic(asObjectAtomic(atomic), ref, depth);
                } else if (value instanceof AtomicReferenceArray<?> atomic) {
                    cleanAtomicArray(asObjectAtomicArray(atomic), depth);
                } else if (value instanceof AtomicMarkableReference<?> atomic) {
                    cleanMarkable(asObjectMarkable(atomic), ref, depth);
                } else if (value instanceof AtomicStampedReference<?> atomic) {
                    cleanStamped(asObjectStamped(atomic), ref, depth);
                } else if (value instanceof Reference<?> reference) {
                    cleanReference(asObjectReference(reference), ref, depth);
                } else {
                    enqueue(value);
                }
                if (!value.getClass().isArray()
                        && !isPlatformName(value.getClass().getName())
                        && this.modContainers.add(value)) {
                    scanInstanceFields(value, value.getClass());
                }
            } catch (Throwable failure) {
                this.failures++;
                logClear("容器异常 " + value.getClass().getName() + ": " + failure);
            } finally {
                this.cleaning.remove(value);
            }
        }

        private void cleanMapLike(Object container, int depth) {
            try {
                Method entrySetMethod = null;
                Method removeMethod = null;
                for (Method method : container.getClass().getMethods()) {
                    if (method.getName().equals("entrySet") && method.getParameterCount() == 0) {
                        entrySetMethod = method;
                    } else if (method.getName().equals("remove")
                            && method.getParameterCount() == 1
                            && method.getParameterTypes()[0] == Object.class) {
                        removeMethod = method;
                    }
                }
                if (entrySetMethod == null || removeMethod == null) {
                    return;
                }
                Object entries = entrySetMethod.invoke(container);
                if (!(entries instanceof Iterable<?> iterable)) {
                    return;
                }
                List<Object> removeKeys = new ArrayList<>();
                for (Object entry : iterable) {
                    if (entry == null) {
                        continue;
                    }
                    Method keyMethod = entry.getClass().getMethod("getKey");
                    Method valueMethod = entry.getClass().getMethod("getValue");
                    Object key = keyMethod.invoke(entry);
                    Object value = valueMethod.invoke(entry);
                    boolean keyHit = isTargetKey(key);
                    boolean hit = keyHit || matchesTarget(value)
                            || (value != null && holdsRef(value, 2));
                    if (hit) {
                        if (value != null && keyHit) {
                            neutralizeFactoryState(value);
                        }
                        removeKeys.add(key);
                    } else {
                        enqueue(key);
                        enqueue(value);
                    }
                }
                for (Object key : removeKeys) {
                    try {
                        removeMethod.invoke(container, key);
                        this.cleared++;
                        logClear("MapLike 项 " + container.getClass().getName()
                                + " key=" + keyDesc(key));
                    } catch (Throwable failure) {
                        this.failures++;
                    }
                }
            } catch (Throwable failure) {
                this.failures++;
                logClear("MapLike 异常 " + container.getClass().getName() + ": " + failure);
            }
        }

        private void cleanMap(Map<Object, Object> map, Ref ref, int depth) {
            List<Map.Entry<Object, Object>> entries;
            try {
                entries = new ArrayList<>(map.entrySet());
            } catch (Throwable failure) {
                this.failures++;
                logClear("Map 快照失败 " + map.getClass().getName() + ": " + failure);
                return;
            }
            boolean force = ref != null && ref.forceShield() && map.isEmpty();
            boolean modOwned = ref != null && ref.modOwned();
            if (isImmutableMap(map)) {
                boolean hit = false;
                Object sample = null;
                for (Map.Entry<Object, Object> entry : entries) {
                    if (mapEntryHits(entry.getKey(), entry.getValue(), modOwned)) {
                        hit = true;
                        if (sample == null && entry.getValue() != null
                                && !matchesTarget(entry.getValue())) {
                            sample = entry.getValue();
                        }
                        break;
                    }
                }
                if (hit || force) {
                    if (ref != null && ref.shieldable() && !this.targetPhantom) {
                        ShieldMap<Object, Object> shield = new ShieldMap<>(sample,
                                ref.shieldValueType());
                        if (ref.replace(shield)) {
                            this.replaced++;
                            this.cleared++;
                            logClear("已封锁静态 Map " + ref.where());
                            return;
                        }
                    }
                    if (hit && ref != null) {
                        Map<Object, Object> copy = filteredMap(map, ref);
                        if (ref.replace(copy)) {
                            this.replaced++;
                            this.cleared++;
                            logClear("替换 Map " + ref.where() + " -> " + copy.getClass().getName());
                            cleanContainer(copy, null, depth + 1);
                        } else {
                            this.failures++;
                            logClear("替换 Map 失败 " + ref.where());
                        }
                    } else if (hit) {
                        this.failures++;
                        logClear("不可变 Map 命中但无持有者 " + map.getClass().getName());
                    }
                    return;
                }
            }
            boolean hitAny = false;
            Object shieldSample = null;
            boolean failed = false;
            for (Map.Entry<Object, Object> entry : entries) {
                Object key = entry.getKey();
                Object value = entry.getValue();
                if (mapEntryHits(key, value, modOwned)) {
                    hitAny = true;
                    if (shieldSample == null && value != null && !matchesTarget(value)) {
                        shieldSample = value;
                    }
                    String how = removeMapKey(map, key);
                    if (how == null && modOwned && value != null
                            && (matchesTarget(value) || isSpecialContainer(value) || holdsRef(value, 1))) {
                        if (clearMapEntryValue(map, key)) {
                            how = "Entry.setValue清值";
                        }
                    }
                    if (how != null) {
                        this.cleared++;
                        logClear("Map 项(" + how + ") " + map.getClass().getName()
                                + " key=" + keyDesc(key));
                        if (value != null && !matchesTarget(value)) {
                            if (isSpecialContainer(value)) {
                                cleanContainer(value, null, depth + 1);
                            } else if (modOwned && wrapperHoldsTarget(value)) {
                                deepScanObject(value, 2);
                            } else {
                                enqueue(value);
                            }
                        }
                    } else {
                        failed = true;
                        this.failures++;
                        logClear("Map 项受保护且未能移除 " + map.getClass().getName()
                                + " key=" + keyDesc(key));
                    }
                    continue;
                }
                if (value != null && isSpecialContainer(value)) {
                    cleanContainer(value, new MapValueRef(map, key), depth + 1);
                } else {
                    enqueue(value);
                }
                if (key != null && isSpecialContainer(key)) {
                    cleanContainer(key, null, depth + 1);
                } else {
                    enqueue(key);
                }
            }
            if (failed && ref != null) {
                Map<Object, Object> copy = filteredMap(map, ref);
                if (ref.replace(copy)) {
                    this.replaced++;
                    this.cleared++;
                    logClear("替换 Map(回退) " + ref.where() + " -> " + copy.getClass().getName());
                    cleanContainer(copy, null, depth + 1);
                } else {
                    this.failures++;
                    logClear("替换 Map(回退) 失败 " + ref.where());
                }
            }
            if ((hitAny || force) && ref != null && ref.shieldable() && !this.targetPhantom) {
                ShieldMap<Object, Object> shield = new ShieldMap<>(shieldSample,
                        ref.shieldValueType());
                if (ref.replace(shield)) {
                    this.replaced++;
                    logClear("已封锁静态 Map " + ref.where());
                }
            }
        }

        private void cleanCollection(Collection<Object> collection, Ref ref, int depth) {
            List<Object> snapshot;
            try {
                snapshot = new ArrayList<>(collection);
            } catch (Throwable failure) {
                this.failures++;
                return;
            }
            boolean force = ref != null && ref.forceShield() && collection.isEmpty();
            boolean modOwned = ref != null && ref.modOwned();
            if (isImmutableCollection(collection)) {
                boolean hit = false;
                for (Object element : snapshot) {
                    if (collectionElementHits(element, modOwned)) {
                        hit = true;
                        break;
                    }
                }
                if (hit || force) {
                    Object shield = ref == null || !ref.shieldable() || this.targetPhantom
                            ? null : collectionShield(collection);
                    if (shield != null && ref.replace(shield)) {
                        this.replaced++;
                        this.cleared++;
                        logClear("已封锁静态集合 " + ref.where());
                        return;
                    }
                    if (hit && ref != null) {
                        Collection<Object> copy = filteredCollection(collection, ref);
                        if (ref.replace(copy)) {
                            this.replaced++;
                            this.cleared++;
                            logClear("替换集合 " + ref.where() + " -> " + copy.getClass().getName());
                            cleanContainer(copy, null, depth + 1);
                        } else {
                            this.failures++;
                            logClear("替换集合失败 " + ref.where());
                        }
                    } else if (hit) {
                        this.failures++;
                        logClear("不可变集合命中但无持有者 " + collection.getClass().getName());
                    }
                    return;
                }
            }
            boolean hitAny = false;
            boolean failed = false;
            for (Object element : snapshot) {
                if (collectionElementHits(element, modOwned)) {
                    hitAny = true;
                    String how = removeCollectionElement(collection, element);
                    if (how != null) {
                        this.cleared++;
                        logClear("集合项(" + how + ") " + collection.getClass().getName()
                                + " [" + cls(element) + "]");
                        if (element != null && !matchesTarget(element) && modOwned) {
                            deepScanObject(element, 2);
                        }
                    } else {
                        failed = true;
                        this.failures++;
                        logClear("集合项受保护且未能移除 " + collection.getClass().getName()
                                + " [" + cls(element) + "]");
                    }
                    continue;
                }
                if (element != null && isSpecialContainer(element)) {
                    cleanContainer(element, new CollectionRef(collection, element), depth + 1);
                } else {
                    enqueue(element);
                }
            }
            if (failed && ref != null) {
                Collection<Object> copy = filteredCollection(collection, ref);
                if (ref.replace(copy)) {
                    this.replaced++;
                    this.cleared++;
                    logClear("替换集合(回退) " + ref.where() + " -> " + copy.getClass().getName());
                    cleanContainer(copy, null, depth + 1);
                } else {
                    this.failures++;
                    logClear("替换集合(回退) 失败 " + ref.where());
                }
            }
            if ((hitAny || force) && ref != null && ref.shieldable() && !this.targetPhantom) {
                Object shield = collectionShield(collection);
                if (shield != null && ref.replace(shield)) {
                    this.replaced++;
                    logClear("已封锁静态集合 " + ref.where());
                }
            }
        }

        private static Object collectionShield(Collection<?> collection) {
            if (collection instanceof Set<?>) {
                return new ShieldSet<>();
            }
            if (collection instanceof List<?>) {
                return new ShieldList<>();
            }
            return null;
        }

        private boolean containerHasTarget(Object value) {
            if (value instanceof Map<?, ?> map) {
                try {
                    for (Map.Entry<?, ?> entry : map.entrySet()) {
                        if (matchesTarget(entry.getKey()) || matchesTarget(entry.getValue())) {
                            return true;
                        }
                    }
                } catch (Throwable ignored) {
                }
                return false;
            }
            if (value instanceof Collection<?> collection) {
                try {
                    for (Object element : collection) {
                        if (matchesTarget(element)
                                || (element != null && isSpecialContainer(element)
                                && holdsRef(element, 2))) {
                            return true;
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
            return false;
        }

        private void cleanArray(Object array, Ref ref, int depth) {
            Class<?> component = array.getClass().getComponentType();
            if (component.isPrimitive()) {
                return;
            }
            int length = Array.getLength(array);
            boolean force = ref != null && ref.forceShield();
            boolean modOwned = ref != null && ref.modOwned();
            if (!force && ref != null && ref.shieldable()) {
                for (int index = 0; index < length; index++) {
                    if (containerHasTarget(Array.get(array, index))) {
                        force = true;
                        break;
                    }
                }
            }
            for (int index = 0; index < length; index++) {
                Object element = Array.get(array, index);
                if (matchesTarget(element)
                        || (modOwned && isSameRootPhantom(element))) {
                    try {
                        Array.set(array, index, null);
                        this.cleared++;
                        logClear("数组 " + component.getName() + "[" + index + "]");
                    } catch (Throwable failure) {
                        this.failures++;
                        logClear("数组置空失败 " + component.getName() + "[" + index + "]");
                    }
                    continue;
                }
                if (element != null && isSpecialContainer(element)) {
                    cleanContainer(element, new ArrayRef(array, index,
                            ref != null && ref.shieldable(),
                            force,
                            ref == null ? null : ref.shieldValueType(),
                            modOwned), depth + 1);
                    continue;
                }
                if (element != null && modOwned && wrapperHoldsTarget(element)) {
                    deepScanObject(element, 2);
                    continue;
                }
                enqueue(element);
            }
        }

        private void cleanOptional(Optional<Object> optional, Ref ref, int depth) {
            Object value = optional.orElse(null);
            if (value == null) {
                return;
            }
            if (matchesTarget(value)
                    || (isSpecialContainer(value) && holdsRef(value, 2))) {
                if (OPTIONAL_VALUE != null && write(optional, OPTIONAL_VALUE, null)) {
                    this.cleared++;
                    logClear("Optional " + ref.where());
                } else if (ref.replace(null)) {
                    this.cleared++;
                    logClear("Optional 置空 " + ref.where());
                } else {
                    this.failures++;
                    logClear("Optional 清除失败 " + ref.where());
                }
                return;
            }
            if (isSpecialContainer(value)) {
                cleanContainer(value, new OptionalRef(optional), depth + 1);
            } else {
                enqueue(value);
            }
        }

        private void cleanAtomic(AtomicReference<Object> atomic, Ref ref, int depth) {
            Object value = atomic.get();
            if (value == null) {
                return;
            }
            if (matchesTarget(value)
                    || (isSpecialContainer(value) && holdsRef(value, 2))) {
                try {
                    atomic.set(null);
                    this.cleared++;
                    logClear("AtomicReference " + ref.where());
                } catch (Throwable failure) {
                    this.failures++;
                    logClear("AtomicReference 清除失败 " + ref.where());
                }
                return;
            }
            if (isSpecialContainer(value)) {
                cleanContainer(value, new AtomicRef(atomic), depth + 1);
            } else {
                enqueue(value);
            }
        }

        private void cleanAtomicArray(AtomicReferenceArray<Object> atomic, int depth) {
            int length = atomic.length();
            for (int index = 0; index < length; index++) {
                Object element = atomic.get(index);
                if (matchesTarget(element)
                        || (element != null && isSpecialContainer(element) && holdsRef(element, 2))) {
                    try {
                        atomic.set(index, null);
                        this.cleared++;
                        logClear("AtomicReferenceArray[" + index + "]");
                    } catch (Throwable failure) {
                        this.failures++;
                    }
                    continue;
                }
                if (element != null && isSpecialContainer(element)) {
                    cleanContainer(element, new AtomicArrayRef(atomic, index), depth + 1);
                } else {
                    enqueue(element);
                }
            }
        }

        private void cleanMarkable(AtomicMarkableReference<Object> atomic, Ref ref, int depth) {
            boolean mark = atomic.isMarked();
            Object value = atomic.getReference();
            if (value == null) {
                return;
            }
            if (matchesTarget(value)
                    || (isSpecialContainer(value) && holdsRef(value, 2))) {
                try {
                    atomic.set(null, mark);
                    this.cleared++;
                    logClear("AtomicMarkableReference " + ref.where());
                } catch (Throwable failure) {
                    this.failures++;
                }
                return;
            }
            if (isSpecialContainer(value)) {
                cleanContainer(value, new AtomicMarkableRef(atomic, mark), depth + 1);
            } else {
                enqueue(value);
            }
        }

        private void cleanStamped(AtomicStampedReference<Object> atomic, Ref ref, int depth) {
            int stamp = atomic.getStamp();
            Object value = atomic.getReference();
            if (value == null) {
                return;
            }
            if (matchesTarget(value)
                    || (isSpecialContainer(value) && holdsRef(value, 2))) {
                try {
                    atomic.set(null, stamp);
                    this.cleared++;
                    logClear("AtomicStampedReference " + ref.where());
                } catch (Throwable failure) {
                    this.failures++;
                }
                return;
            }
            if (isSpecialContainer(value)) {
                cleanContainer(value, new AtomicStampedRef(atomic, stamp), depth + 1);
            } else {
                enqueue(value);
            }
        }

        private void cleanReference(Reference<Object> reference, Ref ref, int depth) {
            Object value;
            try {
                value = reference.get();
            } catch (Throwable failure) {
                return;
            }
            if (value == null) {
                return;
            }
            if (matchesTarget(value)
                    || (isSpecialContainer(value) && holdsRef(value, 2))) {
                try {
                    reference.clear();
                    this.cleared++;
                    logClear("Reference " + reference.getClass().getName() + " " + ref.where());
                } catch (Throwable failure) {
                    this.failures++;
                    logClear("Reference.clear 失败 " + ref.where());
                }
                return;
            }
            if (isSpecialContainer(value)) {
                cleanContainer(value, null, depth + 1);
            } else {
                enqueue(value);
            }
        }

        private String removeMapKey(Map<Object, Object> map, Object key) {
            try {
                map.remove(key);
                if (!map.containsKey(key)) {
                    return "直接";
                }
            } catch (Throwable ignored) {
            }
            try {
                Iterator<Map.Entry<Object, Object>> iterator = map.entrySet().iterator();
                while (iterator.hasNext()) {
                    Map.Entry<Object, Object> entry = iterator.next();
                    if (sameKey(entry.getKey(), key)) {
                        iterator.remove();
                        break;
                    }
                }
                if (!map.containsKey(key)) {
                    return "迭代器";
                }
            } catch (Throwable ignored) {
            }
            if (map instanceof WeakHashMap<?, ?>) {
                try {
                    Iterator<Map.Entry<Object, Object>> iterator = map.entrySet().iterator();
                    while (iterator.hasNext()) {
                        Map.Entry<Object, Object> entry = iterator.next();
                        if (!sameKey(entry.getKey(), key)) {
                            continue;
                        }
                        if (entry instanceof Reference<?> reference) {
                            reference.clear();
                            if (REFERENCE_REFERENT != null) {
                                write(entry, REFERENCE_REFERENT, null);
                            }
                        }
                        if (WEAKMAP_ENTRY_VALUE != null
                                && WEAKMAP_ENTRY_VALUE.getDeclaringClass().isInstance(entry)) {
                            write(entry, WEAKMAP_ENTRY_VALUE, null);
                        }
                        try {
                            entry.setValue(null);
                        } catch (Throwable ignored) {
                        }
                        break;
                    }
                    map.get(key);
                    if (!map.containsKey(key)) {
                        return "弱key引用清空";
                    }
                    logClear("WeakHashMap 兜底后仍存在 " + map.getClass().getName()
                            + " key=" + keyDesc(key));
                } catch (Throwable failure) {
                    logClear("WeakHashMap 兜底异常 " + failure);
                }
            }
            return null;
        }

        private boolean clearMapEntryValue(Map<Object, Object> map, Object key) {
            try {
                for (Map.Entry<Object, Object> entry : map.entrySet()) {
                    if (!sameKey(entry.getKey(), key)) {
                        continue;
                    }
                    Object old = entry.getValue();
                    if (matchesTarget(old)
                            || (old != null && (isSpecialContainer(old) || holdsRef(old, 1)))) {
                        entry.setValue(null);
                        return true;
                    }
                }
            } catch (Throwable ignored) {
            }
            return false;
        }

        private String removeCollectionElement(Collection<Object> collection, Object element) {
            boolean removedAny = false;
            for (int attempt = 0; attempt < 16; attempt++) {
                if (!containsIdentity(collection, element)) {
                    return removedAny ? "直接(重复)" : "直接";
                }
                try {
                    if (!collection.remove(element)) {
                        break;
                    }
                    removedAny = true;
                } catch (Throwable failure) {
                    break;
                }
            }
            try {
                Set<Object> keep = Collections.newSetFromMap(new IdentityHashMap<>());
                for (Object value : collection) {
                    if (value != element) {
                        keep.add(value);
                    }
                }
                collection.retainAll(keep);
                if (!containsIdentity(collection, element)) {
                    return "retainAll";
                }
            } catch (Throwable ignored) {
            }
            try {
                Iterator<Object> iterator = collection.iterator();
                while (iterator.hasNext()) {
                    if (iterator.next() == element) {
                        iterator.remove();
                        break;
                    }
                }
                if (!containsIdentity(collection, element)) {
                    return "迭代器";
                }
            } catch (Throwable ignored) {
            }
            try {
                if (unsafeFilterArrayList(collection, element)
                        && !containsIdentity(collection, element)) {
                    return "Unsafe(ArrayList)";
                }
            } catch (Throwable ignored) {
            }
            try {
                if (unsafeFilterClassInstanceMultiMap(collection, element)) {
                    return "Unsafe(ClassInstanceMultiMap)";
                }
            } catch (Throwable ignored) {
            }
            return null;
        }

        @SuppressWarnings("unchecked")
        private boolean unsafeFilterClassInstanceMultiMap(Collection<Object> collection, Object element) {
            if (!(collection instanceof ClassInstanceMultiMap<?>) || CIM_ALL_INSTANCES == null) {
                return false;
            }
            try {
                Object oldAllInstances = read(collection, CIM_ALL_INSTANCES);
                if (!(oldAllInstances instanceof List<?> allInstances)) {
                    return false;
                }
                List<Object> nextAllInstances = new ArrayList<>();
                boolean changed = false;
                for (Object value : allInstances) {
                    if (value == element) {
                        changed = true;
                    } else {
                        nextAllInstances.add(value);
                    }
                }
                if (!changed) {
                    return false;
                }
                if (!write(collection, CIM_ALL_INSTANCES, nextAllInstances)) {
                    return false;
                }
                if (CIM_BY_CLASS != null) {
                    Object oldByClass = read(collection, CIM_BY_CLASS);
                    if (oldByClass instanceof Map<?, ?> byClass) {
                        Map<Object, Object> nextByClass = new HashMap<>();
                        for (Map.Entry<?, ?> entry : byClass.entrySet()) {
                            Object value = entry.getValue();
                            if (value == oldAllInstances) {
                                nextByClass.put(entry.getKey(), nextAllInstances);
                            } else if (value instanceof List<?> list) {
                                List<Object> copy = new ArrayList<>();
                                for (Object item : list) {
                                    if (item != element) {
                                        copy.add(item);
                                    }
                                }
                                nextByClass.put(entry.getKey(), copy);
                            } else {
                                nextByClass.put(entry.getKey(), value);
                            }
                        }
                        write(collection, CIM_BY_CLASS, nextByClass);
                    }
                }
                return !containsIdentity(collection, element);
            } catch (Throwable ignored) {
                return false;
            }
        }

        private boolean unsafeFilterArrayList(Collection<Object> collection, Object element) {
            if (!(collection instanceof ArrayList<?>)
                    || ARRAYLIST_ELEMENT_DATA == null || ARRAYLIST_SIZE == null
                    || ABSTRACT_LIST_MOD_COUNT == null) {
                return false;
            }
            Object[] data = (Object[]) read(collection, ARRAYLIST_ELEMENT_DATA);
            if (data == null) {
                return false;
            }
            int size = readInt(collection, ARRAYLIST_SIZE);
            if (size < 0 || size > data.length) {
                return false;
            }
            Object[] next = new Object[data.length];
            int count = 0;
            boolean changed = false;
            for (int index = 0; index < size; index++) {
                Object value = data[index];
                if (value == element) {
                    changed = true;
                    continue;
                }
                next[count++] = value;
            }
            if (!changed) {
                return false;
            }
            if (!write(collection, ARRAYLIST_ELEMENT_DATA, next)) {
                return false;
            }
            if (!writeInt(collection, ARRAYLIST_SIZE, count)) {
                return false;
            }
            int modCount = readInt(collection, ABSTRACT_LIST_MOD_COUNT);
            writeInt(collection, ABSTRACT_LIST_MOD_COUNT, modCount + 1);
            return true;
        }

        private static boolean containsIdentity(Collection<?> collection, Object element) {
            try {
                for (Object value : collection) {
                    if (value == element) {
                        return true;
                    }
                }
            } catch (Throwable ignored) {
                return true;
            }
            return false;
        }

        private static boolean sameKey(Object first, Object second) {
            if (first == second) {
                return true;
            }
            if (first == null || second == null) {
                return false;
            }
            try {
                return first.equals(second);
            } catch (Throwable ignored) {
                return false;
            }
        }

        private boolean mapEntryHits(Object key, Object value) {
            return mapEntryHits(key, value, false);
        }

        private boolean mapEntryHits(Object key, Object value, boolean modOwned) {
            return matchesTarget(key) || matchesTarget(value)
                    || (key instanceof Integer id && this.targetIds.contains(id) && holdsRef(value, 2))
                    || (key != null && isSpecialContainer(key) && holdsRef(key, 2))
                    || (value != null && isSpecialContainer(value) && holdsRef(value, 2))
                    || (modOwned && wrapperHoldsTarget(value))
                    || (modOwned && isSameRootPhantom(value))
                    || (modOwned && isSameRootPhantom(key));
        }

        private boolean collectionElementHits(Object element) {
            return collectionElementHits(element, false);
        }

        private boolean collectionElementHits(Object element, boolean modOwned) {
            return matchesTarget(element)
                    || (element != null && isSpecialContainer(element) && holdsRef(element, 2))
                    || (modOwned && wrapperHoldsTarget(element))
                    || (modOwned && isSameRootPhantom(element));
        }

        private boolean wrapperHoldsTarget(Object value) {
            if (value == null || value instanceof Entity || isSpecialContainer(value)
                    || matchesTarget(value) || skipHolder(value.getClass())
                    || isRealPlatformClass(value.getClass())) {
                return false;
            }
            int checked = 0;
            for (Class<?> type = value.getClass(); type != null && type != Object.class;
                 type = type.getSuperclass()) {
                if (isRealPlatformClass(type)) {
                    break;
                }
                for (Field field : fieldsOf(type)) {
                    if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) {
                        continue;
                    }
                    if (++checked > 128) {
                        return false;
                    }
                    Object nested = read(value, field);
                    if (nested == null) {
                        continue;
                    }
                    if (matchesTarget(nested)) {
                        return true;
                    }
                    if ((nested instanceof Map<?, ?> || nested instanceof Collection<?>
                            || nested.getClass().isArray()) && holdsRef(nested, 1)) {
                        return true;
                    }
                }
                Class<?> parent = type.getSuperclass();
                if (parent == null || isRealPlatformClass(parent)) {
                    break;
                }
            }
            return false;
        }

        private boolean deepScanObject(Object value, int depth) {
            if (isOwnedAiComponent(value) || isPlatformTrackingComponent(value)) {
                return false;
            }
            if (value == null || depth < 0 || isAnyTarget(value) || value instanceof Entity
                    || value instanceof BossEvent || isTargetKey(value)) {
                return false;
            }
            Class<?> type = value.getClass();
            if (skipHolder(type) || isRealPlatformClass(type)) {
                return false;
            }
            if (!this.deepScanned.add(value)) {
                return true;
            }
            scanInstanceFields(value, type);
            if (depth == 0) {
                return true;
            }
            for (Class<?> current = type; current != null && current != Object.class;
                 current = current.getSuperclass()) {
                if (skipHolder(current) || isRealPlatformClass(current)) {
                    break;
                }
                for (Field field : fieldsOf(current)) {
                    if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) {
                        continue;
                    }
                    Object child = read(value, field);
                    if (child == null || isSpecialContainer(child) || isTargetEntity(child)
                            || isRealPlatformClass(child.getClass())
                            || skipHolder(child.getClass())) {
                        continue;
                    }
                    deepScanObject(child, depth - 1);
                }
            }
            return true;
        }

        private boolean holdsRef(Object value, int depth) {
            return holdsRef(value, depth, Collections.newSetFromMap(new IdentityHashMap<>()));
        }

        private boolean holdsRef(Object value, int depth, Set<Object> seen) {
            if (value == null) {
                return false;
            }
            if (matchesTarget(value)) {
                return true;
            }
            if (depth <= 0) {
                return false;
            }
            if (value instanceof Reference<?> reference) {
                return holdsRef(reference.get(), depth - 1, seen);
            }
            if (value instanceof Optional<?> optional) {
                return holdsRef(optional.orElse(null), depth - 1, seen);
            }
            if (value instanceof AtomicReference<?> atomic) {
                return holdsRef(atomic.get(), depth - 1, seen);
            }
            if (value instanceof AtomicReferenceArray<?> atomic) {
                int length = Math.min(atomic.length(), SHALLOW_LIMIT);
                for (int i = 0; i < length; i++) {
                    if (holdsRef(atomic.get(i), depth - 1, seen)) {
                        return true;
                    }
                }
                return false;
            }
            if (value instanceof AtomicMarkableReference<?> atomic) {
                return holdsRef(atomic.getReference(), depth - 1, seen);
            }
            if (value instanceof AtomicStampedReference<?> atomic) {
                return holdsRef(atomic.getReference(), depth - 1, seen);
            }
            if (value instanceof Map<?, ?> map) {
                if (!seen.add(value)) {
                    return false;
                }
                int count = 0;
                try {
                    for (Map.Entry<?, ?> entry : map.entrySet()) {
                        if (++count > SHALLOW_LIMIT) {
                            break;
                        }
                        if (holdsRef(entry.getKey(), depth - 1, seen)
                                || holdsRef(entry.getValue(), depth - 1, seen)) {
                            return true;
                        }
                    }
                } catch (Throwable ignored) {
                }
                return false;
            }
            if (value instanceof Collection<?> collection) {
                if (!seen.add(value)) {
                    return false;
                }
                int count = 0;
                try {
                    for (Object element : collection) {
                        if (++count > SHALLOW_LIMIT) {
                            break;
                        }
                        if (holdsRef(element, depth - 1, seen)) {
                            return true;
                        }
                    }
                } catch (Throwable ignored) {
                }
                return false;
            }
            if (value.getClass().isArray()) {
                if (value.getClass().getComponentType().isPrimitive() || !seen.add(value)) {
                    return false;
                }
                int length = Math.min(Array.getLength(value), SHALLOW_LIMIT);
                for (int i = 0; i < length; i++) {
                    if (holdsRef(Array.get(value, i), depth - 1, seen)) {
                        return true;
                    }
                }
                return false;
            }
            Class<?> type = value.getClass();
            if (value instanceof Entity || skipHolder(type) || !seen.add(value)) {
                return false;
            }
            int count = 0;
            for (Class<?> current = type; current != null && current != Object.class;
                 current = current.getSuperclass()) {
                if (skipHolder(current)) {
                    break;
                }
                for (Field field : fieldsOf(current)) {
                    if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) {
                        continue;
                    }
                    if (++count > SHALLOW_LIMIT) {
                        return false;
                    }
                    if (holdsRef(read(value, field), depth - 1, seen)) {
                        return true;
                    }
                }
            }
            return false;
        }

        private boolean isTargetKey(Object value) {
            if (value instanceof Long longKey) {
                return this.targetLongKeys.contains(longKey);
            }
            if (value instanceof UUID uuid) {
                return this.targetUuids.contains(uuid);
            }
            if (value instanceof String string) {
                return this.targetUuidStrings.contains(string);
            }
            return false;
        }

        private Map<Object, Object> filteredMap(Map<Object, Object> map, Ref ref) {
            Map<Object, Object> kept = new LinkedHashMap<>();
            boolean modOwned = ref != null && ref.modOwned();
            for (Map.Entry<Object, Object> entry : map.entrySet()) {
                if (!mapEntryHits(entry.getKey(), entry.getValue(), modOwned)) {
                    kept.put(entry.getKey(), entry.getValue());
                }
            }
            Class<?> expected = ref == null ? null : ref.expected();
            try {
                if (map instanceof ImmutableMap
                        || (expected != null && ImmutableMap.class.isAssignableFrom(expected))) {
                    return ImmutableMap.copyOf(kept);
                }
                if (map instanceof ConcurrentMap
                        || (expected != null && ConcurrentMap.class.isAssignableFrom(expected))) {
                    return new ConcurrentHashMap<>(kept);
                }
                if (map instanceof WeakHashMap<?, ?>) {
                    return new WeakHashMap<>(kept);
                }
                if (map instanceof HashMap<?, ?>) {
                    return new HashMap<>(kept);
                }
            } catch (Throwable ignored) {
            }
            return kept;
        }

        private Collection<Object> filteredCollection(Collection<Object> collection, Ref ref) {
            List<Object> kept = new ArrayList<>();
            boolean modOwned = ref != null && ref.modOwned();
            for (Object element : collection) {
                if (!collectionElementHits(element, modOwned)) {
                    kept.add(element);
                }
            }
            Class<?> expected = ref == null ? null : ref.expected();
            try {
                if (collection instanceof ImmutableList
                        || (expected != null && ImmutableList.class.isAssignableFrom(expected))) {
                    return ImmutableList.copyOf(kept);
                }
                if (collection instanceof ImmutableSet
                        || (expected != null && ImmutableSet.class.isAssignableFrom(expected))) {
                    return ImmutableSet.copyOf(kept);
                }
            } catch (Throwable ignored) {
            }
            if (collection instanceof Set
                    || (expected != null && Set.class.isAssignableFrom(expected))) {
                return new LinkedHashSet<>(kept);
            }
            return kept;
        }
    }

    /** 写丢弃、迭代为空、get 返回新的空值：让模组线程的 put/putIfAbsent 无处落地。 */
    private static final class ShieldMap<K, V> extends java.util.AbstractMap<K, V> {
        private final Constructor<?> valueConstructor;
        private final Class<?> valueType;

        private ShieldMap(Object sample, Class<?> valueType) {
            Constructor<?> constructor = null;
            Class<?> type = sample == null ? valueType : sample.getClass();
            if (type != null) {
                try {
                    constructor = type.getDeclaredConstructor();
                    constructor.setAccessible(true);
                } catch (Throwable ignored) {
                }
            }
            this.valueConstructor = constructor;
            this.valueType = type;
        }

        @SuppressWarnings("unchecked")
        private V newValue() {
            if (this.valueConstructor != null) {
                try {
                    return (V) this.valueConstructor.newInstance();
                } catch (Throwable ignored) {
                }
            }
            Class<?> type = this.valueType;
            if (type == null) {
                return null;
            }
            try {
                if (Map.class.isAssignableFrom(type)) {
                    return (V) new LinkedHashMap<>();
                }
                if (Set.class.isAssignableFrom(type)) {
                    return (V) new LinkedHashSet<>();
                }
                if (Collection.class.isAssignableFrom(type) || Iterable.class.isAssignableFrom(type)) {
                    return (V) new ArrayList<>();
                }
                if (type == Long.class) {
                    return (V) Long.valueOf(0L);
                }
                if (type == Integer.class) {
                    return (V) Integer.valueOf(0);
                }
                if (type == Short.class) {
                    return (V) Short.valueOf((short) 0);
                }
                if (type == Byte.class) {
                    return (V) Byte.valueOf((byte) 0);
                }
                if (type == Float.class) {
                    return (V) Float.valueOf(0.0F);
                }
                if (type == Double.class) {
                    return (V) Double.valueOf(0.0D);
                }
                if (type == Boolean.class) {
                    return (V) Boolean.FALSE;
                }
                if (type == Character.class) {
                    return (V) Character.valueOf('\0');
                }
                if (type.isArray()) {
                    return (V) Array.newInstance(type.getComponentType(), 0);
                }
            } catch (Throwable ignored) {
            }
            return null;
        }

        @Override
        public V get(Object key) {
            return newValue();
        }

        @Override
        public V getOrDefault(Object key, V defaultValue) {
            V value = newValue();
            return value == null ? defaultValue : value;
        }

        @Override
        public V put(K key, V value) {
            return null;
        }

        @Override
        public V putIfAbsent(K key, V value) {
            return newValue();
        }

        @Override
        public V computeIfAbsent(K key,
                                 java.util.function.Function<? super K, ? extends V> mapping) {
            V value = newValue();
            return value == null && mapping != null ? mapping.apply(key) : value;
        }

        @Override
        public V compute(K key,
                         java.util.function.BiFunction<? super K, ? super V, ? extends V> remap) {
            return newValue();
        }

        @Override
        public V merge(K key, V value,
                       java.util.function.BiFunction<? super V, ? super V, ? extends V> remap) {
            return value;
        }

        @Override
        public void putAll(Map<? extends K, ? extends V> source) {
        }

        @Override
        public V remove(Object key) {
            return null;
        }

        @Override
        public void clear() {
        }

        @Override
        public int size() {
            return 0;
        }

        @Override
        public boolean isEmpty() {
            return true;
        }

        @Override
        public boolean containsKey(Object key) {
            return false;
        }

        @Override
        public boolean containsValue(Object value) {
            return false;
        }

        @Override
        public Set<Entry<K, V>> entrySet() {
            return Collections.emptySet();
        }

        @Override
        public Set<K> keySet() {
            return Collections.emptySet();
        }

        @Override
        public Collection<V> values() {
            return Collections.emptyList();
        }

        @Override
        public void forEach(java.util.function.BiConsumer<? super K, ? super V> action) {
        }
    }

    private static final class ShieldSet<E> extends java.util.AbstractSet<E> {
        @Override
        public Iterator<E> iterator() {
            return Collections.emptyIterator();
        }

        @Override
        public int size() {
            return 0;
        }

        @Override
        public boolean add(E value) {
            return false;
        }

        @Override
        public boolean addAll(Collection<? extends E> values) {
            return false;
        }

        @Override
        public boolean remove(Object value) {
            return false;
        }

        @Override
        public void clear() {
        }

        @Override
        public boolean contains(Object value) {
            return false;
        }

        @Override
        public boolean containsAll(Collection<?> values) {
            return false;
        }
    }

    private static final class ShieldList<E> extends AbstractList<E> {
        @Override
        public E get(int index) {
            return null;
        }

        @Override
        public int size() {
            return 0;
        }

        @Override
        public boolean add(E value) {
            return false;
        }

        @Override
        public void add(int index, E value) {
        }

        @Override
        public E set(int index, E value) {
            return null;
        }

        @Override
        public E remove(int index) {
            return null;
        }

        @Override
        public boolean remove(Object value) {
            return false;
        }

        @Override
        public void clear() {
        }

        @Override
        public Iterator<E> iterator() {
            return Collections.emptyIterator();
        }
    }

    private static boolean isImmutableMap(Map<?, ?> map) {
        if (map instanceof ImmutableMap) {
            return true;
        }
        String name = map.getClass().getName();
        return name.startsWith("java.util.Collections$Unmodifiable")
                || name.startsWith("java.util.Collections$Singleton")
                || name.startsWith("java.util.ImmutableCollections");
    }

    private static boolean isImmutableCollection(Collection<?> collection) {
        if (collection instanceof ImmutableList || collection instanceof ImmutableSet) {
            return true;
        }
        String name = collection.getClass().getName();
        return name.startsWith("java.util.Collections$Unmodifiable")
                || name.startsWith("java.util.Collections$Singleton")
                || name.startsWith("java.util.Collections$Empty")
                || name.startsWith("java.util.Arrays$ArrayList")
                || name.startsWith("java.util.ImmutableCollections");
    }

    private static final ClassValue<Boolean> MAP_LIKE_CACHE = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            if (!Iterable.class.isAssignableFrom(type) || isPlatformName(type.getName())
                    || isRealPlatformClass(type)) {
                return false;
            }
            boolean remove = false;
            boolean entrySet = false;
            try {
                for (Method method : type.getMethods()) {
                    if (method.getName().equals("remove")
                            && method.getParameterCount() == 1
                            && method.getParameterTypes()[0] == Object.class) {
                        remove = true;
                    } else if (method.getName().equals("entrySet")
                            && method.getParameterCount() == 0) {
                        entrySet = true;
                    }
                }
            } catch (Throwable ignored) {
                return false;
            }
            return remove && entrySet;
        }
    };

    private static boolean isMapLike(Object value) {
        return value != null && !(value instanceof Map)
                && MAP_LIKE_CACHE.get(value.getClass());
    }

    private static boolean isSpecialContainer(Object value) {
        return value instanceof Map<?, ?> || value instanceof Collection<?>
                || value.getClass().isArray()
                || value instanceof Optional<?>
                || value instanceof AtomicReference<?>
                || value instanceof AtomicReferenceArray<?>
                || value instanceof AtomicMarkableReference<?>
                || value instanceof AtomicStampedReference<?>
                || value instanceof Reference<?>;
    }

    @SuppressWarnings("unchecked")
    private static Map<Object, Object> asObjectMap(Map<?, ?> map) {
        return (Map<Object, Object>) map;
    }

    @SuppressWarnings("unchecked")
    private static Collection<Object> asObjectCollection(Collection<?> collection) {
        return (Collection<Object>) collection;
    }

    @SuppressWarnings("unchecked")
    private static Optional<Object> asObjectOptional(Optional<?> optional) {
        return (Optional<Object>) optional;
    }

    @SuppressWarnings("unchecked")
    private static AtomicReference<Object> asObjectAtomic(AtomicReference<?> atomic) {
        return (AtomicReference<Object>) atomic;
    }

    @SuppressWarnings("unchecked")
    private static AtomicReferenceArray<Object> asObjectAtomicArray(AtomicReferenceArray<?> atomic) {
        return (AtomicReferenceArray<Object>) atomic;
    }

    @SuppressWarnings("unchecked")
    private static AtomicMarkableReference<Object> asObjectMarkable(AtomicMarkableReference<?> atomic) {
        return (AtomicMarkableReference<Object>) atomic;
    }

    @SuppressWarnings("unchecked")
    private static AtomicStampedReference<Object> asObjectStamped(AtomicStampedReference<?> atomic) {
        return (AtomicStampedReference<Object>) atomic;
    }

    @SuppressWarnings("unchecked")
    private static Reference<Object> asObjectReference(Reference<?> reference) {
        return (Reference<Object>) reference;
    }

    private static String cls(Object value) {
        return value == null ? "null" : value.getClass().getName();
    }

    private static String keyDesc(Object key) {
        if (key == null || key instanceof UUID || key instanceof String
                || key instanceof Number || key instanceof Boolean) {
            return String.valueOf(key);
        }
        return key.getClass().getName();
    }

    private static final ClassValue<Field[]> FIELDS = new ClassValue<>() {
        @Override
        protected Field[] computeValue(Class<?> type) {
            try {
                return type.getDeclaredFields();
            } catch (Throwable failure) {
                return new Field[0];
            }
        }
    };

    private static final Map<Class<?>, Field[]> RESTORED_FIELDS =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Set<Class<?>> FORCED_EMPTY =
            Collections.synchronizedSet(Collections.newSetFromMap(new IdentityHashMap<>()));

    private static Field[] fieldsOf(Class<?> type) {
        Field[] restored = RESTORED_FIELDS.get(type);
        return restored != null ? restored : FIELDS.get(type);
    }

    private static Field[] fieldsForced(Class<?> type) {
        Field[] known = fieldsOf(type);
        if (known.length > 0 || FORCED_EMPTY.contains(type)) {
            return known;
        }
        int attempts = type.isHidden() ? 1 : 4;
        for (int attempt = 0; attempt < attempts; attempt++) {
            restoreReflectionData(type);
            try {
                Field[] fields = type.getDeclaredFields();
                if (fields.length > 0) {
                    RESTORED_FIELDS.put(type, fields);
                    return fields;
                }
            } catch (Throwable ignored) {
            }
            if (attempt + 1 < attempts) {
                Thread.onSpinWait();
            }
        }
        FORCED_EMPTY.add(type);
        return known;
    }

    private static void restoreReflectionData(Class<?> type) {
        try {
            if (UNSAFE != null && CLASS_REFLECTION_DATA != null
                    && U_OBJECT_OFFSET != null && U_PUT_OBJECT != null) {
                long offset = (Long) U_OBJECT_OFFSET.invoke(UNSAFE, CLASS_REFLECTION_DATA);
                U_PUT_OBJECT.invoke(UNSAFE, type, offset, null);
                return;
            }
            if (CLASS_REFLECTION_DATA_SETTER != null) {
                CLASS_REFLECTION_DATA_SETTER.invokeWithArguments(type, null);
            }
        } catch (Throwable ignored) {
        }
    }

    private static final Object UNSAFE;
    private static final Method U_STATIC_BASE;
    private static final Method U_STATIC_OFFSET;
    private static final Method U_OBJECT_OFFSET;
    private static final Method U_GET_OBJECT;
    private static final Method U_PUT_OBJECT;
    private static final Method U_GET_INT;
    private static final Method U_PUT_INT;
    private static final MethodHandle MH_STATIC_BASE;
    private static final MethodHandle MH_STATIC_OFFSET;
    private static final MethodHandle MH_OBJECT_OFFSET;
    private static final MethodHandle MH_GET_OBJECT;
    private static final MethodHandle MH_PUT_OBJECT;
    private static final MethodHandle MH_GET_INT;
    private static final MethodHandle MH_PUT_INT;
    private static final Map<Field, FieldSlot> FIELD_SLOTS = new ConcurrentHashMap<>();
    private static final MethodHandle CLASSLOADER_CLASSES_GETTER;
    private static final Field CLASSLOADER_CLASSES;
    private static final Field CLASS_REFLECTION_DATA;
    private static final MethodHandle CLASS_REFLECTION_DATA_SETTER;
    private static final Field OPTIONAL_VALUE;
    private static final Field ARRAYLIST_ELEMENT_DATA;
    private static final Field ARRAYLIST_SIZE;
    private static final Field ABSTRACT_LIST_MOD_COUNT;
    private static final Field REFERENCE_REFERENT;
    private static final Field WEAKMAP_ENTRY_VALUE;
    private static final Field CIM_ALL_INSTANCES;
    private static final Field CIM_BY_CLASS;
    private static final Field ENTITY_LEVEL_CALLBACK_FIELD;
    private static final String CLASS_LOAD_ERROR;

    static {
        Object unsafe = null;
        Method staticBase = null;
        Method staticOffset = null;
        Method objectOffset = null;
        Method getObject = null;
        Method putObject = null;
        Method getInt = null;
        Method putInt = null;
        try {
            Class<?> unsafeType = Class.forName("sun.misc.Unsafe");
            Field theUnsafe = unsafeType.getDeclaredField("theUnsafe");
            theUnsafe.setAccessible(true);
            unsafe = theUnsafe.get(null);
            staticBase = unsafeType.getMethod("staticFieldBase", Field.class);
            staticOffset = unsafeType.getMethod("staticFieldOffset", Field.class);
            objectOffset = unsafeType.getMethod("objectFieldOffset", Field.class);
            getObject = unsafeType.getMethod("getObject", Object.class, long.class);
            putObject = unsafeType.getMethod("putObject", Object.class, long.class, Object.class);
            getInt = unsafeType.getMethod("getInt", Object.class, long.class);
            putInt = unsafeType.getMethod("putInt", Object.class, long.class, int.class);
        } catch (Throwable failure) {
            System.out.println(TAG + " Unsafe 初始化失败，退回反射: " + failure);
        }
        UNSAFE = unsafe;
        U_STATIC_BASE = staticBase;
        U_STATIC_OFFSET = staticOffset;
        U_OBJECT_OFFSET = objectOffset;
        U_GET_OBJECT = getObject;
        U_PUT_OBJECT = putObject;
        U_GET_INT = getInt;
        U_PUT_INT = putInt;

        MethodHandle mhStaticBase = null;
        MethodHandle mhStaticOffset = null;
        MethodHandle mhObjectOffset = null;
        MethodHandle mhGetObject = null;
        MethodHandle mhPutObject = null;
        MethodHandle mhGetInt = null;
        MethodHandle mhPutInt = null;
        try {
            MethodHandles.Lookup lookup = MethodHandles.lookup();
            if (staticBase != null) {
                mhStaticBase = lookup.unreflect(staticBase);
                mhStaticOffset = lookup.unreflect(staticOffset);
                mhObjectOffset = lookup.unreflect(objectOffset);
                mhGetObject = lookup.unreflect(getObject);
                mhPutObject = lookup.unreflect(putObject);
                mhGetInt = lookup.unreflect(getInt);
                mhPutInt = lookup.unreflect(putInt);
            }
        } catch (Throwable ignored) {
        }
        MH_STATIC_BASE = mhStaticBase;
        MH_STATIC_OFFSET = mhStaticOffset;
        MH_OBJECT_OFFSET = mhObjectOffset;
        MH_GET_OBJECT = mhGetObject;
        MH_PUT_OBJECT = mhPutObject;
        MH_GET_INT = mhGetInt;
        MH_PUT_INT = mhPutInt;

        // ZuluJDK 17 会把 ClassLoader.classes 从核心反射过滤掉，getDeclaredField 永远拿不到；
        // 用可信 Lookup 的 findGetter 读，不受该过滤影响。字段实际类型可能是 ArrayList 或 Vector。
        MethodHandle classLoaderClassesGetter = null;
        String classLoadError = null;
        try {
            MethodHandles.Lookup lookup = trustedLookup();
            Throwable last = null;
            for (Class<?> fieldType : new Class<?>[]{ArrayList.class, java.util.Vector.class}) {
                try {
                    classLoaderClassesGetter = lookup.findGetter(ClassLoader.class, "classes", fieldType);
                    break;
                } catch (Throwable failure) {
                    last = failure;
                }
            }
            if (classLoaderClassesGetter == null && last != null) {
                classLoadError = last.toString();
            }
        } catch (Throwable failure) {
            classLoadError = failure.toString();
        }
        CLASSLOADER_CLASSES_GETTER = classLoaderClassesGetter;
        CLASS_LOAD_ERROR = classLoadError;

        Field classLoaderClasses = null;
        try {
            classLoaderClasses = ClassLoader.class.getDeclaredField("classes");
        } catch (Throwable ignored) {
        }
        CLASSLOADER_CLASSES = classLoaderClasses;

        Field reflectionData = null;
        MethodHandle reflectionDataSetter = null;
        try {
            reflectionData = Class.class.getDeclaredField("reflectionData");
        } catch (Throwable ignored) {
        }
        if (reflectionData == null) {
            try {
                reflectionDataSetter = trustedLookup().findSetter(
                        Class.class, "reflectionData", java.lang.ref.SoftReference.class);
            } catch (Throwable ignored) {
            }
        }
        CLASS_REFLECTION_DATA = reflectionData;
        CLASS_REFLECTION_DATA_SETTER = reflectionDataSetter;

        Field optionalValue = null;
        try {
            optionalValue = Optional.class.getDeclaredField("value");
        } catch (Throwable ignored) {
        }
        OPTIONAL_VALUE = optionalValue;

        Field elementData = null;
        Field arrayListSize = null;
        Field modCount = null;
        try {
            elementData = ArrayList.class.getDeclaredField("elementData");
        } catch (Throwable ignored) {
        }
        try {
            arrayListSize = ArrayList.class.getDeclaredField("size");
        } catch (Throwable ignored) {
        }
        try {
            modCount = AbstractList.class.getDeclaredField("modCount");
        } catch (Throwable ignored) {
        }
        ARRAYLIST_ELEMENT_DATA = elementData;
        ARRAYLIST_SIZE = arrayListSize;
        ABSTRACT_LIST_MOD_COUNT = modCount;

        Field referenceReferent = null;
        try {
            referenceReferent = Reference.class.getDeclaredField("referent");
        } catch (Throwable ignored) {
        }
        REFERENCE_REFERENT = referenceReferent;

        Field weakMapEntryValue = null;
        try {
            weakMapEntryValue = Class.forName("java.util.WeakHashMap$Entry")
                    .getDeclaredField("value");
        } catch (Throwable ignored) {
        }
        WEAKMAP_ENTRY_VALUE = weakMapEntryValue;

        // 运行时 MC 字段是 SRG 名，不能按名字找；按类型识别 Map / List。
        Field cimAllInstances = null;
        Field cimByClass = null;
        for (Field field : ClassInstanceMultiMap.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            Class<?> fieldType = field.getType();
            if (List.class.isAssignableFrom(fieldType)
                    || Collection.class.isAssignableFrom(fieldType)) {
                cimAllInstances = field;
            } else if (Map.class.isAssignableFrom(fieldType)) {
                cimByClass = field;
            }
        }
        CIM_ALL_INSTANCES = cimAllInstances;
        CIM_BY_CLASS = cimByClass;
        if (cimAllInstances == null || cimByClass == null) {
            System.out.println(TAG + " ClassInstanceMultiMap 字段识别失败 all="
                    + cimAllInstances + " byClass=" + cimByClass);
        }

        Field levelCallbackField = null;
        for (Field field : FIELDS.get(Entity.class)) {
            if (field.getType() == EntityInLevelCallback.class) {
                levelCallbackField = field;
                break;
            }
        }
        ENTITY_LEVEL_CALLBACK_FIELD = levelCallbackField;
    }

    private static MethodHandles.Lookup trustedLookup() throws Throwable {
        Class<?> reflectionFactory = Class.forName("sun.reflect.ReflectionFactory");
        Class<?> lookupClass = Class.forName("java.lang.invoke.MethodHandles$Lookup");
        Object factory = reflectionFactory.getMethod("getReflectionFactory").invoke(null);
        Object constructor = reflectionFactory.getMethod("newConstructorForSerialization",
                        Class.class, Constructor.class)
                .invoke(factory, lookupClass,
                        lookupClass.getDeclaredConstructor(Class.class, Class.class, int.class));
        return (MethodHandles.Lookup) ((Constructor<?>) constructor)
                .newInstance(Object.class, null, -1);
    }

    private static final class FieldSlot {
        private final boolean isStatic;
        private final MethodHandle getter;
        private final MethodHandle setter;
        private final MethodHandle intGetter;
        private final MethodHandle intSetter;

        private FieldSlot(Field field) {
            this.isStatic = Modifier.isStatic(field.getModifiers());
            MethodHandle get = null;
            MethodHandle set = null;
            MethodHandle getInt = null;
            MethodHandle setInt = null;
            if (UNSAFE != null && MH_GET_OBJECT != null) {
                try {
                    MethodHandle baseGet = MethodHandles.insertArguments(MH_GET_OBJECT, 0, UNSAFE);
                    MethodHandle baseSet = MethodHandles.insertArguments(MH_PUT_OBJECT, 0, UNSAFE);
                    MethodHandle baseGetInt = MH_GET_INT == null
                            ? null : MethodHandles.insertArguments(MH_GET_INT, 0, UNSAFE);
                    MethodHandle basePutInt = MH_PUT_INT == null
                            ? null : MethodHandles.insertArguments(MH_PUT_INT, 0, UNSAFE);
                    if (this.isStatic) {
                        Object base = MH_STATIC_BASE.invoke(field);
                        long offset = (Long) MH_STATIC_OFFSET.invoke(field);
                        get = MethodHandles.insertArguments(
                                MethodHandles.insertArguments(baseGet, 0, base), 1, offset);
                        set = MethodHandles.insertArguments(
                                MethodHandles.insertArguments(baseSet, 0, base), 1, offset);
                        if (baseGetInt != null) {
                            getInt = MethodHandles.insertArguments(
                                    MethodHandles.insertArguments(baseGetInt, 0, base), 1, offset);
                            setInt = MethodHandles.insertArguments(
                                    MethodHandles.insertArguments(basePutInt, 0, base), 1, offset);
                        }
                    } else {
                        long offset = (Long) MH_OBJECT_OFFSET.invoke(field);
                        get = MethodHandles.insertArguments(baseGet, 1, offset);
                        set = MethodHandles.insertArguments(baseSet, 1, offset);
                        if (baseGetInt != null) {
                            getInt = MethodHandles.insertArguments(baseGetInt, 1, offset);
                            setInt = MethodHandles.insertArguments(basePutInt, 1, offset);
                        }
                    }
                    get = get.asType(this.isStatic
                            ? MethodType.methodType(Object.class)
                            : MethodType.methodType(Object.class, Object.class));
                    set = set.asType(this.isStatic
                            ? MethodType.methodType(void.class, Object.class)
                            : MethodType.methodType(void.class, Object.class, Object.class));
                    if (field.getType() == int.class && getInt != null) {
                        getInt = getInt.asType(this.isStatic
                                ? MethodType.methodType(int.class)
                                : MethodType.methodType(int.class, Object.class));
                        setInt = setInt.asType(this.isStatic
                                ? MethodType.methodType(void.class, int.class)
                                : MethodType.methodType(void.class, Object.class, int.class));
                    } else {
                        getInt = null;
                        setInt = null;
                    }
                } catch (Throwable ignored) {
                    get = null;
                    set = null;
                    getInt = null;
                    setInt = null;
                }
            }
            this.getter = get;
            this.setter = set;
            this.intGetter = getInt;
            this.intSetter = setInt;
        }
    }

    private static Object read(Object holder, Field field) {
        boolean isStatic = Modifier.isStatic(field.getModifiers());
        FieldSlot slot = FIELD_SLOTS.computeIfAbsent(field, FieldSlot::new);
        if (slot.getter != null) {
            try {
                return isStatic ? slot.getter.invoke() : slot.getter.invoke(holder);
            } catch (Throwable ignored) {
            }
        }
        try {
            field.setAccessible(true);
            return field.get(isStatic ? null : holder);
        } catch (Throwable ignored) {
            return NativeRefs.read(holder, field);
        }
    }

    private static boolean write(Object holder, Field field, Object value) {
        boolean isStatic = Modifier.isStatic(field.getModifiers());
        FieldSlot slot = FIELD_SLOTS.computeIfAbsent(field, FieldSlot::new);
        if (slot.setter != null) {
            try {
                if (isStatic) {
                    slot.setter.invoke(value);
                } else {
                    slot.setter.invoke(holder, value);
                }
                return true;
            } catch (Throwable ignored) {
            }
        }
        try {
            field.setAccessible(true);
            field.set(isStatic ? null : holder, value);
            return true;
        } catch (Throwable ignored) {
            return NativeRefs.write(holder, field, value);
        }
    }

    private static int readInt(Object holder, Field field) {
        boolean isStatic = Modifier.isStatic(field.getModifiers());
        FieldSlot slot = FIELD_SLOTS.computeIfAbsent(field, FieldSlot::new);
        if (slot.intGetter != null) {
            try {
                return isStatic ? (int) slot.intGetter.invoke() : (int) slot.intGetter.invoke(holder);
            } catch (Throwable ignored) {
            }
        }
        try {
            field.setAccessible(true);
            return field.getInt(isStatic ? null : holder);
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private static boolean writeInt(Object holder, Field field, int value) {
        boolean isStatic = Modifier.isStatic(field.getModifiers());
        FieldSlot slot = FIELD_SLOTS.computeIfAbsent(field, FieldSlot::new);
        if (slot.intSetter != null) {
            try {
                if (isStatic) {
                    slot.intSetter.invoke(value);
                } else {
                    slot.intSetter.invoke(holder, value);
                }
                return true;
            } catch (Throwable ignored) {
            }
        }
        try {
            field.setAccessible(true);
            field.setInt(isStatic ? null : holder, value);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
