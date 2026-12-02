package wakaba.hiiro.fuckrainmelody.init;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import wakaba.hiiro.fuckrainmelody.eot.EndOfTimeLightning;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import wakaba.hiiro.fuckrainmelody.item.DeathItem;
import wakaba.hiiro.fuckrainmelody.item.EndOfTimeItem;
import wakaba.hiiro.fuckrainmelody.item.FuckRainMelodyItem;

public class ModInit {

    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "fuckrainmelody");

    public static final  DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, "fuckrainmelody");

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, "fuckrainmelody");

    public static final RegistryObject<EntityType<EndOfTimeLightning>> ENDOFTIME_LIGHTNING =
            ENTITIES.register("endoftime_lightning", () -> EntityType.Builder
                    .<EndOfTimeLightning>of(EndOfTimeLightning::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).clientTrackingRange(32).updateInterval(20).noSave().noSummon()
                    .build("fuckrainmelody:endoftime_lightning"));

    public static final RegistryObject<Item> DEATH_ITEM = ITEMS.register("death_item",
            () -> new DeathItem(new Item.Properties()));

    public static final RegistryObject<Item> FUCKRAINMELODY_ITEM = ITEMS.register("fuckrainmelody_item",
            () -> new FuckRainMelodyItem(new Item.Properties()));

    public static final RegistryObject<Item> ENDOFTIME_ITEM = ITEMS.register("endoftime_item",
            () -> new EndOfTimeItem(new Item.Properties()));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("tab",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("Rain Melody"))
                    .icon(() -> new ItemStack(ENDOFTIME_ITEM.get()))
                    .displayItems((p_259814_, p_259752_)
                    -> {
                        p_259752_.accept(ENDOFTIME_ITEM.get());
                        p_259752_.accept(FUCKRAINMELODY_ITEM.get());
                    })
                    .build());

    public static void init(IEventBus EventBus) {
        TABS.register(EventBus);
        ITEMS.register(EventBus);
        ENTITIES.register(EventBus);
    }


}
