package wakaba.hiiro.fuckrainmelody.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.eot.EndOfTimeNetwork;
import wakaba.hiiro.fuckrainmelody.eot.EndOfTimeState;

@Mixin(PlayerList.class)
public abstract class PlayerListTimeMixin {
    @Inject(method = "sendLevelInfo", at = @At("TAIL"))
    private void endoftime$join(ServerPlayer player, ServerLevel level, CallbackInfo ci) {
        EndOfTimeNetwork.send(player, new EndOfTimeNetwork.State(level.dimension().location(), EndOfTimeState.owners(level), false));
        wakaba.hiiro.fuckrainmelody.eot.EndOfTimeCarryState.snapshot(player, level);
    }
}
