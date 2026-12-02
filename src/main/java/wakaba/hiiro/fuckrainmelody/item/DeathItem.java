package wakaba.hiiro.fuckrainmelody.item;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.NotNull;
import wakaba.hiiro.fuckrainmelody.util.KlassUtil;
import wakaba.hiiro.fuckrainmelody.reclasses.LocalDeathPlayer;
import wakaba.hiiro.fuckrainmelody.reclasses.ServerDeathPlayer;
import wakaba.hiiro.fuckrainmelody.reclasses.StopEventBus;

public class DeathItem extends Item{
    public DeathItem(Properties p_41383_) {
        super(p_41383_);
    }

    @Override
    public @NotNull Component getName(@NotNull ItemStack itemstack) {
        return Component.translatable("换玩家指针");
    }

    @Override
    public boolean onEntitySwing(ItemStack itemstack, LivingEntity livingentity) {
        setLocalDeathPlayer();
        setServerDeathPlayer();
        SwapEventBus();
        return false;
    }



    private static void setLocalDeathPlayer(){
        try {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null && player.getClass() != LocalDeathPlayer.class) {
                KlassUtil.setKlass(player, LocalDeathPlayer.class);
            }
        } catch (Throwable t) {
        }
    }

    private static void setServerDeathPlayer(){
        try {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server == null) {
                return;
            }
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (player.getClass() != ServerDeathPlayer.class) {
                    KlassUtil.setKlass(player, ServerDeathPlayer.class);
                }
            }
        } catch (Throwable t) {
        }
    }

    private static void SwapEventBus(){
        try {
            MinecraftForge.EVENT_BUS.shutdown();
            KlassUtil.setKlass(MinecraftForge.EVENT_BUS, StopEventBus.class);
        }
        catch (Throwable e){
            throw new RuntimeException(e);
        }
    }


}
