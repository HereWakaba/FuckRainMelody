package wakaba.hiiro.fuckrainmelody.client.eot;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import wakaba.hiiro.fuckrainmelody.Fuckrainmelody;
import wakaba.hiiro.fuckrainmelody.init.ModInit;

import java.io.IOException;

/** MOD-bus registration only; drawing is driven exclusively by Mixins/entity renderer. */
@Mod.EventBusSubscriber(modid = Fuckrainmelody.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class EndOfTimeShaders {
    public static ShaderInstance world, rain, lightning, edge, tooltip;

    private EndOfTimeShaders() {}

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Fuckrainmelody.MODID, path);
    }

    @SubscribeEvent
    public static void shaders(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(), id("eot_world"), DefaultVertexFormat.POSITION_TEX_COLOR), s -> world = s);
        event.registerShader(new ShaderInstance(event.getResourceProvider(), id("eot_rain"), DefaultVertexFormat.POSITION_TEX_COLOR), s -> rain = s);
        event.registerShader(new ShaderInstance(event.getResourceProvider(), id("eot_lightning"), DefaultVertexFormat.POSITION_TEX_COLOR), s -> lightning = s);
        event.registerShader(new ShaderInstance(event.getResourceProvider(), id("eot_edge"), DefaultVertexFormat.POSITION_TEX_COLOR), s -> edge = s);
        event.registerShader(new ShaderInstance(event.getResourceProvider(), id("eot_tooltip"), DefaultVertexFormat.POSITION_TEX_COLOR), s -> tooltip = s);
        EndOfTimeVisuals.invalidateTargets();
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModInit.ENDOFTIME_LIGHTNING.get(), EndOfTimeLightningRenderer::new);
    }

    @SubscribeEvent
    public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new EndOfTimeSword());
    }
}
