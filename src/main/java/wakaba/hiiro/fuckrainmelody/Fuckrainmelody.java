package wakaba.hiiro.fuckrainmelody;

import com.mojang.logging.LogUtils;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import wakaba.hiiro.fuckrainmelody.init.ModInit;


@SuppressWarnings("removal")
@Mod(Fuckrainmelody.MODID)
public class Fuckrainmelody {

    public static final String MODID = "fuckrainmelody";

    private static final Logger LOGGER = LogUtils.getLogger();

    public Fuckrainmelody() {
        IEventBus EventBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModInit.init(EventBus);
        wakaba.hiiro.fuckrainmelody.eot.EndOfTimeNetwork.register();
    }


}
