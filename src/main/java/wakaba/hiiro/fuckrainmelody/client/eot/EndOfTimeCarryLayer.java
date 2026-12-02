package wakaba.hiiro.fuckrainmelody.client.eot;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Back items use NONE after an explicit model-root transform; never establish a trail owner. */
public final class EndOfTimeCarryLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private final ItemInHandRenderer items;

    public EndOfTimeCarryLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent,
                              ItemInHandRenderer items) {
        super(parent);
        this.items = items;
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        if (player.isSpectator() || player.isInvisible()) return;
        ItemStack stack = EndOfTimeCarry.backStack(player);
        if (stack.isEmpty()) return;
        pose.pushPose();
        try {
            if (getParentModel().young) {
                pose.translate(0, 0.75, 0);
                pose.scale(0.5F, 0.5F, 0.5F);
            }
            EndOfTimeCarry.State state = EndOfTimeCarry.get(player);
            net.minecraft.world.InteractionHand context = state.sourceHand == null ? net.minecraft.world.InteractionHand.MAIN_HAND : state.sourceHand;
            EndOfTimeTrails.begin(player, context, false, state.returning());
            try {
                var matrix = state.returning()
                        ? EndOfTimeCarry.drawMatrix(player, getParentModel(), stack, null, pose)
                        : EndOfTimeCarry.backMatrix(getParentModel(), EndOfTimeCarry.backSide(player));
                EndOfTimeCarry.multiply(pose, matrix);
                items.renderItem(player, stack, ItemDisplayContext.NONE, false, pose, buffers, light);
            } finally {
                EndOfTimeTrails.end();
            }
        } finally {
            pose.popPose();
        }
    }
}
