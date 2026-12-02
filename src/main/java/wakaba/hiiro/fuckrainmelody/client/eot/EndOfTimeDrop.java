package wakaba.hiiro.fuckrainmelody.client.eot;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import wakaba.hiiro.fuckrainmelody.eot.EndOfTimeLanding;

import java.util.WeakHashMap;

public final class EndOfTimeDrop {
    private static final WeakHashMap<ItemEntity, Landing> LANDINGS = new WeakHashMap<>();

    private EndOfTimeDrop() {}

    public static Quaternionf airborne(float age, float seed) {
        float time = age / 20.0F;
        return new Quaternionf().rotationXYZ(time * 1.85F + seed, time * 2.75F + seed * 0.5F,
                time * 3.8F + seed * 0.3F);
    }

    private static Landing pose(ItemEntity entity, float partialTick) {
        Landing state = LANDINGS.computeIfAbsent(entity, ignored -> new Landing());
        float seed = (float) ((entity.getUUID().getLeastSignificantBits() & 65535L) / 65536.0 * Math.PI * 2.0);
        boolean landed = state.update(entity.getAge() + partialTick, seed, entity.onGround(),
                ((EndOfTimeLanding) entity).endoftime$landingAge());
        if (!entity.onGround()) state.height = 0.32F;
        else if (landed) state.height = EndOfTimeSword.supportHeight(state.rotation, 1.3F);
        return state;
    }

    private static Vec3 position(ItemEntity entity, float partialTick) {
        return new Vec3(Mth.lerp(partialTick, entity.xOld, entity.getX()),
                Mth.lerp(partialTick, entity.yOld, entity.getY()), Mth.lerp(partialTick, entity.zOld, entity.getZ()));
    }

    public static Matrix4f pickupPose(ItemEntity entity, float partialTick) {
        Landing state = pose(entity, partialTick);
        Vec3 position = position(entity, partialTick);
        if (state.world != null) {
            Matrix4f result = new Matrix4f(state.world);
            result.m30(result.m30() + (float) (position.x - state.origin.x));
            result.m31(result.m31() + (float) (position.y - state.origin.y));
            result.m32(result.m32() + (float) (position.z - state.origin.z));
            return result;
        }
        return new Matrix4f().translation((float) position.x, (float) position.y + state.height, (float) position.z)
                .rotate(state.rotation).scale(1.3F);
    }

    public static void render(ItemEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffers,
                              int light, ItemRenderer renderer) {
        Landing state = pose(entity, partialTick);
        pose.pushPose();
        try {
            pose.translate(0, state.height, 0);
            pose.mulPose(state.rotation);
            pose.scale(1.3F, 1.3F, 1.3F);
            state.world = EndOfTimeView.toWorld(pose.last().pose());
            state.origin = position(entity, partialTick);
            var stack = entity.getItem();
            renderer.render(stack, ItemDisplayContext.NONE, false, pose, buffers, light, OverlayTexture.NO_OVERLAY,
                    renderer.getModel(stack, entity.level(), null, entity.getId()));
        } finally {
            pose.popPose();
        }
    }

    public static void reset() { LANDINGS.clear(); }

    public static final class Landing {
        private boolean grounded;
        private float height;
        private Quaternionf rotation;
        private Matrix4f world;
        private Vec3 origin;

        public boolean update(float age, float seed, boolean ground, int contactAge) {
            if (!ground) {
                rotation = airborne(age, seed);
                grounded = false;
                return false;
            }
            if (grounded) return false;
            if (contactAge != EndOfTimeLanding.NONE || rotation == null)
                rotation = airborne(contactAge != EndOfTimeLanding.NONE ? contactAge : age, seed);
            grounded = true;
            return true;
        }

        public Quaternionf rotation() { return new Quaternionf(rotation); }
    }
}
