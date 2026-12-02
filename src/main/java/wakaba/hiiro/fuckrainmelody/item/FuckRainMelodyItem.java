package wakaba.hiiro.fuckrainmelody.item;

import com.mojang.logging.LogUtils;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import wakaba.hiiro.fuckrainmelody.util.RemoveUtil2;

public class FuckRainMelodyItem extends Item {
    private static final Logger LOGGER = LogUtils.getLogger();

    public FuckRainMelodyItem(Properties p_41383_) {
        super(new Item.Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide()) {
            try {
                int removed = RemoveUtil2.clearAll(level.getServer());
                LOGGER.info("[cleanup] RemoveUtil2 实体=" + removed);
            } catch (Throwable failure) {
                LOGGER.error("[cleanup] RemoveUtil2 失败", failure);
            }
        }
        return InteractionResultHolder.success(stack);
    }
}
