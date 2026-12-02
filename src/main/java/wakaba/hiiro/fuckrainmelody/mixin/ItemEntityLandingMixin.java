package wakaba.hiiro.fuckrainmelody.mixin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wakaba.hiiro.fuckrainmelody.eot.EndOfTimeLanding;
import wakaba.hiiro.fuckrainmelody.item.EndOfTimeItem;

@Mixin(ItemEntity.class)
public abstract class ItemEntityLandingMixin implements EndOfTimeLanding {
    @Unique private static final EntityDataAccessor<Integer> endoftime$landing =
            SynchedEntityData.defineId(ItemEntity.class, EntityDataSerializers.INT);

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void endoftime$define(CallbackInfo ci) {
        ((ItemEntity) (Object) this).getEntityData().define(endoftime$landing, EndOfTimeLanding.NONE);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void endoftime$contact(CallbackInfo ci) {
        ItemEntity entity = (ItemEntity) (Object) this;
        if (entity.level().isClientSide || !(entity.getItem().getItem() instanceof EndOfTimeItem)) return;
        int age = entity.getEntityData().get(endoftime$landing);
        if (entity.onGround() && age == EndOfTimeLanding.NONE) entity.getEntityData().set(endoftime$landing, entity.getAge());
        else if (!entity.onGround() && age != EndOfTimeLanding.NONE) entity.getEntityData().set(endoftime$landing, EndOfTimeLanding.NONE);
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void endoftime$save(CompoundTag tag, CallbackInfo ci) {
        int age = endoftime$landingAge();
        if (age != EndOfTimeLanding.NONE) tag.putInt("fuckrainmelody:landing_age", age);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void endoftime$load(CompoundTag tag, CallbackInfo ci) {
        if (tag.contains("fuckrainmelody:landing_age"))
            ((ItemEntity) (Object) this).getEntityData().set(endoftime$landing, tag.getInt("fuckrainmelody:landing_age"));
    }

    @Override
    public int endoftime$landingAge() {
        return ((ItemEntity) (Object) this).getEntityData().get(endoftime$landing);
    }
}
