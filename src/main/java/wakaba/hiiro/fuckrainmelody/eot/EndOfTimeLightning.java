package wakaba.hiiro.fuckrainmelody.eot;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

public final class EndOfTimeLightning extends Entity {
    public EndOfTimeLightning(EntityType<? extends EndOfTimeLightning> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public long seed() {
        return getUUID().getLeastSignificantBits();
    }

    public float visualAge(float partialTick) {
        return (tickCount + partialTick) / 20.0F;
    }

    public float height() {
        return (float) Math.max(32.0, Math.min(96.0, level().getMaxBuildHeight() - getY() + 8.0));
    }

    @Override
    public void tick() {
        if (tickCount >= 18 && !level().isClientSide) setRemoved(RemovalReason.DISCARDED);
    }

    @Override
    public void defineSynchedData() {}

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 512.0 * 512.0;
    }
}
