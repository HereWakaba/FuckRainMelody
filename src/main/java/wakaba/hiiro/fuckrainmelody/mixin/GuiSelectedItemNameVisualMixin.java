package wakaba.hiiro.fuckrainmelody.mixin;

import net.minecraft.client.gui.Gui;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeSword;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeText;

@Mixin(Gui.class)
public abstract class GuiSelectedItemNameVisualMixin {
    @Redirect(method = "renderSelectedItemName(Lnet/minecraft/client/gui/GuiGraphics;I)V", remap = false, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;getHighlightTip(Lnet/minecraft/network/chat/Component;)Lnet/minecraft/network/chat/Component;"))
    private Component eot$selectedName(ItemStack stack, Component original) {
        Component tip = stack.getHighlightTip(original);
        return EndOfTimeSword.isSword(stack) ? EndOfTimeText.mark(tip) : tip;
    }
}
