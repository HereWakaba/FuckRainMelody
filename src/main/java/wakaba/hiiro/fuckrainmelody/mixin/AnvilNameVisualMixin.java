package wakaba.hiiro.fuckrainmelody.mixin;

import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeSword;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeText;

/** The one vanilla item-name getString() display: scope the formatter to the actual anvil stack. */
@Mixin(AnvilScreen.class)
public abstract class AnvilNameVisualMixin {
    @Shadow private EditBox name;

    @Inject(method = "subInit", at = @At("TAIL"))
    private void eot$editableName(CallbackInfo ci) {
        AnvilScreen screen = (AnvilScreen) (Object) this;
        name.setFormatter((part, offset) -> {
            boolean marked = EndOfTimeSword.isSword(screen.getMenu().getSlot(0).getItem());
            return FormattedCharSequence.forward(part, marked ? Style.EMPTY.withFont(EndOfTimeText.FONT) : Style.EMPTY);
        });
    }
}
