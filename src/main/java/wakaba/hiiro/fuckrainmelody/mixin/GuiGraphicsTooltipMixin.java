package wakaba.hiiro.fuckrainmelody.mixin;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeSword;
import wakaba.hiiro.fuckrainmelody.client.eot.EndOfTimeTooltip;

import java.util.List;

@Mixin(GuiGraphics.class)
public abstract class GuiGraphicsTooltipMixin {
    @Shadow(remap = false) private ItemStack tooltipStack;

    @Inject(method = "renderTooltipInternal", at = @At("HEAD"), cancellable = true)
    private void eot$tooltip(Font font, List<ClientTooltipComponent> components, int x, int y,
                             ClientTooltipPositioner positioner, CallbackInfo ci) {
        if (!EndOfTimeSword.isSword(tooltipStack)) return;
        EndOfTimeTooltip.render((GuiGraphics) (Object) this, font, components, x, y, positioner);
        ci.cancel(); // Before RenderTooltipEvent.Pre/Color; ordinary tooltips remain untouched.
    }
}
