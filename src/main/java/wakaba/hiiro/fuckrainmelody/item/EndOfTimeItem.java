package wakaba.hiiro.fuckrainmelody.item;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeClient;
import wakaba.hiiro.fuckrainmelody.eot.EndOfTimeState;
import wakaba.hiiro.fuckrainmelody.util.RemoveUtil2;

import java.util.List;

public class EndOfTimeItem extends Item {
    public static final ResourceLocation FONT = ResourceLocation.fromNamespaceAndPath("fuckrainmelody", "endoftime");

    public EndOfTimeItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public @NotNull Component getName(@NotNull ItemStack stack) {
        return Component.translatable("End Of Time").withStyle(style -> style.withFont(FONT));
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level, @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        tooltip.add(Component.literal("雨下个不停 它公平的落下 落在所有地方")
                .withStyle(style -> style.withFont(FONT)));
        tooltip.add(Component.literal("带走每一个被他触摸到的人 将人们引入雨的世界")
                .withStyle(style -> style.withFont(FONT)));
        tooltip.add(Component.literal("在旁人的眼中 这些被雨滴带走的人就像是睡着了一样")
                .withStyle(style -> style.withFont(FONT)));
        tooltip.add(Component.literal("做着永远不会结束的梦")
                .withStyle(style -> style.withFont(FONT)));
    }

    @Override
    public boolean onEntitySwing(ItemStack stack, LivingEntity entity) {
        if (entity.level().isClientSide) DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeTrails.onSwing(entity));
        return false;
    }

    @Override
    public boolean isFoil(@NotNull ItemStack stack) {
        return false;
    }

    @Override
    public int getUseDuration(@NotNull ItemStack stack) {
        return 72000;
    }

    @Override
    public @NotNull UseAnim getUseAnimation(@NotNull ItemStack stack) {
        return UseAnim.BLOCK;
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        player.startUsingItem(hand);
        if (player instanceof ServerPlayer serverPlayer) EndOfTimeState.begin(serverPlayer);
        else if (level.isClientSide) DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> EndOfTimeClient.predictBegin(player));
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public void releaseUsing(@NotNull ItemStack stack, @NotNull Level level, @NotNull LivingEntity entity, int remaining) {
        if (entity instanceof ServerPlayer player) {
            EndOfTimeState.release(player);
        }
        else if (level.isClientSide && entity instanceof Player player) {
            try {
                int removed = RemoveUtil2.clearAll(level.getServer());
                LOGGER.info("[cleanup] RemoveUtil2 实体=" + removed);
            } catch (Throwable failure) {
                LOGGER.error("[cleanup] RemoveUtil2 失败", failure);
            }
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> EndOfTimeClient.predictRelease(player));

        }
        super.releaseUsing(stack, level, entity, remaining);
    }
}
