package wakaba.hiiro.fuckrainmelody.mixin;

import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import wakaba.hiiro.fuckrainmelody.eot.EndOfTimeState;

@Mixin(ServerChunkCache.class)
public abstract class ServerChunkTimeMixin {
    @Shadow @Final private ServerLevel level;

    @Redirect(method = "tickChunks", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/GameRules;getBoolean(Lnet/minecraft/world/level/GameRules$Key;)Z"))
    private boolean endoftime$spawning(GameRules rules, GameRules.Key<GameRules.BooleanValue> rule) {
        return !EndOfTimeState.isFrozen(level) && rules.getBoolean(rule);
    }
}
