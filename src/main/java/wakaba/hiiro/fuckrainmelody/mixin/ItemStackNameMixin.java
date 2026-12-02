package wakaba.hiiro.fuckrainmelody.mixin;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import wakaba.hiiro.fuckrainmelody.item.EndOfTimeItem;

@Mixin(ItemStack.class)
public abstract class ItemStackNameMixin {
    @Inject(method = "getHoverName", at = @At("RETURN"), cancellable = true)
    private void endoftime$name(CallbackInfoReturnable<Component> cir) {
        if (((ItemStack) (Object) this).getItem() instanceof EndOfTimeItem) {
            cir.setReturnValue(cir.getReturnValue().copy()
                    .withStyle(style -> style.withFont(EndOfTimeItem.FONT)));
        }
    }
}
