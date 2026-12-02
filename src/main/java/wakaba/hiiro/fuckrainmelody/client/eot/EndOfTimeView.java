package wakaba.hiiro.fuckrainmelody.client.eot;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class EndOfTimeView {
    private static final Matrix4f PROJECTION = new Matrix4f();
    private static final Matrix4f WORLD_PROJECTION = new Matrix4f();
    private static final Matrix4f WORLD_TO_HAND = new Matrix4f();
    private static final Matrix4f HAND_TO_WORLD = new Matrix4f();
    private static final Matrix4f VIEW = new Matrix4f();
    private static final Matrix4f INVERSE_VIEW = new Matrix4f();
    private static Vec3 camera = Vec3.ZERO;
    private static boolean projectionReady;
    private static boolean worldPass;
    private static boolean handPass;

    private EndOfTimeView() {}

    public static void beginFrame() {
        projectionReady = worldPass = handPass = false;
    }

    public static Matrix4f captureProjection(Matrix4f projection) {
        PROJECTION.set(projection);
        projectionReady = true;
        return projection;
    }

    public static boolean stableEffects() {
        float release = EndOfTimeClient.releaseAge();
        return EndOfTimeClient.isFrozen() || EndOfTimeClient.rainAmount() > 0.0001F
                || EndOfTimeClient.charge() > 0.0001F || release >= 0 && release < 0.3F;
    }

    public static Matrix4f worldProjection(Matrix4f original) {
        Matrix4f selected = projectionReady && stableEffects() ? new Matrix4f(PROJECTION) : original;
        WORLD_PROJECTION.set(selected);
        return selected;
    }

    public static Matrix4f skyProjection(Matrix4f original) {
        return projectionReady ? new Matrix4f(PROJECTION) : original;
    }

    public static void captureWorld(PoseStack view, Camera activeCamera) {
        VIEW.set(view.last().pose());
        INVERSE_VIEW.set(VIEW).invert();
        camera = activeCamera.getPosition();
        worldPass = true;
        handPass = false;
    }

    public static void endWorld() {
        worldPass = false;
    }

    public static void beginHands() {
        WORLD_TO_HAND.set(RenderSystem.getProjectionMatrix()).invert().mul(WORLD_PROJECTION);
        HAND_TO_WORLD.set(WORLD_TO_HAND).invert();
        handPass = true;
    }

    public static void endHands() {
        handPass = false;
    }

    public static boolean inWorld() { return worldPass; }
    public static boolean inHands() { return handPass; }

    public static Matrix4f toWorld(Matrix4f viewPose) {
        Matrix4f result = new Matrix4f().translation((float) camera.x, (float) camera.y, (float) camera.z).mul(INVERSE_VIEW);
        if (handPass) result.mul(HAND_TO_WORLD);
        return result.mul(RenderSystem.getModelViewMatrix()).mul(viewPose);
    }

    public static Matrix4f toEye(Matrix4f worldPose) {
        Matrix4f result = new Matrix4f(RenderSystem.getModelViewMatrix()).invert();
        if (handPass) result.mul(WORLD_TO_HAND);
        return result.mul(VIEW).translate((float) -camera.x, (float) -camera.y, (float) -camera.z).mul(worldPose);
    }
}
