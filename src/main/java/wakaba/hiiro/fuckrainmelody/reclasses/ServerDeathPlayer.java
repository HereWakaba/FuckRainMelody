package wakaba.hiiro.fuckrainmelody.reclasses;

import com.mojang.authlib.GameProfile;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.stats.Stats;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;

public class ServerDeathPlayer extends ServerPlayer {
    public ServerDeathPlayer(MinecraftServer p_254143_, ServerLevel p_254435_, GameProfile p_253651_) {
        super(p_254143_, p_254435_, p_253651_);
    }


    @Override
    public float getHealth() {
        return 0.0f;
    }

    @Override
    public void setHealth(float p_254735_) {
    }

    @Override
    public boolean isDeadOrDying() {
        return true;
    }

    @Override
    public boolean isAlive() {
        return false;
    }

    @Override
    public void die(DamageSource p_21014_) {
        if (!ForgeHooks.onLivingDeath(this, p_21014_)) {
            if (!this.isRemoved() && !this.dead) {
                Entity entity = p_21014_.getEntity();
                LivingEntity livingentity = this.getKillCredit();
                if (this.deathScore >= 0 && livingentity != null) {
                    livingentity.awardKillScore(this, this.deathScore, p_21014_);
                }

                if (this.isSleeping()) {
                    this.stopSleeping();
                }

                if (!this.level().isClientSide && this.hasCustomName()) {
                    LOGGER.info("Named entity {} died: {}", this, this.getCombatTracker().getDeathMessage().getString());
                }

                this.dead = true;
                this.getCombatTracker().recheckStatus();
                Level level = this.level();
                if (level instanceof ServerLevel) {
                    ServerLevel serverlevel = (ServerLevel)level;
                    if (entity == null || entity.killedEntity(serverlevel, this)) {
                        this.gameEvent(GameEvent.ENTITY_DIE);
                        this.dropAllDeathLoot(p_21014_);
                        this.createWitherRose(livingentity);
                    }

                    this.level().broadcastEntityEvent(this, (byte)3);
                }

                this.setPose(Pose.DYING);
            }

        }
    }

    @Override
    public void tick() {
        if (!ForgeHooks.onLivingTick(this)) {
            super.tick();
            this.updatingUsingItem();
            this.updateSwimAmount();
            if (!this.level().isClientSide) {
                int i = this.getArrowCount();
                if (i > 0) {
                    if (this.removeArrowTime <= 0) {
                        this.removeArrowTime = 20 * (30 - i);
                    }

                    --this.removeArrowTime;
                    if (this.removeArrowTime <= 0) {
                        this.setArrowCount(i - 1);
                    }
                }

                int j = this.getStingerCount();
                if (j > 0) {
                    if (this.removeStingerTime <= 0) {
                        this.removeStingerTime = 20 * (30 - j);
                    }

                    --this.removeStingerTime;
                    if (this.removeStingerTime <= 0) {
                        this.setStingerCount(j - 1);
                    }
                }

                this.detectEquipmentUpdates();
                if (this.tickCount % 20 == 0) {
                    this.getCombatTracker().recheckStatus();
                }

                if (this.isSleeping() && !this.checkBedExists()) {
                    this.stopSleeping();
                }
            }

            if (!this.isRemoved()) {
                this.aiStep();
            }

            double d1 = this.getX() - this.xo;
            double d0 = this.getZ() - this.zo;
            float f = (float)(d1 * d1 + d0 * d0);
            float f1 = this.yBodyRot;
            float f2 = 0.0F;
            this.oRun = this.run;
            float f3 = 0.0F;
            if (f > 0.0025000002F) {
                f3 = 1.0F;
                f2 = (float)Math.sqrt((double)f) * 3.0F;
                float f4 = (float) Mth.atan2(d0, d1) * (180F / (float)Math.PI) - 90.0F;
                float f5 = Mth.abs(Mth.wrapDegrees(this.getYRot()) - f4);
                if (95.0F < f5 && f5 < 265.0F) {
                    f1 = f4 - 180.0F;
                } else {
                    f1 = f4;
                }
            }

            if (this.attackAnim > 0.0F) {
                f1 = this.getYRot();
            }

            if (!this.onGround()) {
                f3 = 0.0F;
            }

            this.run += (f3 - this.run) * 0.3F;
            this.level().getProfiler().push("headTurn");
            f2 = this.tickHeadTurn(f1, f2);
            this.level().getProfiler().pop();
            this.level().getProfiler().push("rangeChecks");

            while(this.getYRot() - this.yRotO < -180.0F) {
                this.yRotO -= 360.0F;
            }

            while(this.getYRot() - this.yRotO >= 180.0F) {
                this.yRotO += 360.0F;
            }

            while(this.yBodyRot - this.yBodyRotO < -180.0F) {
                this.yBodyRotO -= 360.0F;
            }

            while(this.yBodyRot - this.yBodyRotO >= 180.0F) {
                this.yBodyRotO += 360.0F;
            }

            while(this.getXRot() - this.xRotO < -180.0F) {
                this.xRotO -= 360.0F;
            }

            while(this.getXRot() - this.xRotO >= 180.0F) {
                this.xRotO += 360.0F;
            }

            while(this.yHeadRot - this.yHeadRotO < -180.0F) {
                this.yHeadRotO -= 360.0F;
            }

            while(this.yHeadRot - this.yHeadRotO >= 180.0F) {
                this.yHeadRotO += 360.0F;
            }

            this.level().getProfiler().pop();
            this.animStep += f2;
            if (this.isFallFlying()) {
                ++this.fallFlyTicks;
            } else {
                this.fallFlyTicks = 0;
            }

            if (this.isSleeping()) {
                this.setXRot(0.0F);
            }

        }
    }

    @Override
    public boolean hurt(DamageSource p_21016_, float p_21017_) {
        if (!ForgeHooks.onLivingAttack(this, p_21016_, p_21017_)) {
            return false;
        } else if (this.isInvulnerableTo(p_21016_)) {
            return false;
        } else if (this.level().isClientSide) {
            return false;
        } else if (this.isDeadOrDying()) {
            return false;
        } else if (p_21016_.is(DamageTypeTags.IS_FIRE) && this.hasEffect(MobEffects.FIRE_RESISTANCE)) {
            return false;
        } else {
            if (this.isSleeping() && !this.level().isClientSide) {
                this.stopSleeping();
            }

            this.noActionTime = 0;
            float f = p_21017_;
            boolean flag = false;
            float f1 = 0.0F;
            if (p_21017_ > 0.0F && this.isDamageSourceBlocked(p_21016_)) {
                ShieldBlockEvent ev = ForgeHooks.onShieldBlock(this, p_21016_, p_21017_);
                if (!ev.isCanceled()) {
                    if (ev.shieldTakesDamage()) {
                        this.hurtCurrentlyUsedShield(p_21017_);
                    }

                    f1 = ev.getBlockedDamage();
                    p_21017_ -= ev.getBlockedDamage();
                    if (!p_21016_.is(DamageTypeTags.IS_PROJECTILE)) {
                        Entity entity = p_21016_.getDirectEntity();
                        if (entity instanceof LivingEntity) {
                            LivingEntity livingentity = (LivingEntity)entity;
                            this.blockUsingShield(livingentity);
                        }
                    }

                    flag = p_21017_ <= 0.0F;
                }
            }

            if (p_21016_.is(DamageTypeTags.IS_FREEZING) && this.getType().is(EntityTypeTags.FREEZE_HURTS_EXTRA_TYPES)) {
                p_21017_ *= 5.0F;
            }

            this.walkAnimation.setSpeed(1.5F);
            boolean flag1 = true;
            if ((float)this.invulnerableTime > 10.0F && !p_21016_.is(DamageTypeTags.BYPASSES_COOLDOWN)) {
                if (p_21017_ <= this.lastHurt) {
                    return false;
                }

                this.actuallyHurt(p_21016_, p_21017_ - this.lastHurt);
                this.lastHurt = p_21017_;
                flag1 = false;
            } else {
                this.lastHurt = p_21017_;
                this.invulnerableTime = 20;
                this.actuallyHurt(p_21016_, p_21017_);
                this.hurtDuration = 10;
                this.hurtTime = this.hurtDuration;
            }

            if (p_21016_.is(DamageTypeTags.DAMAGES_HELMET) && !this.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) {
                this.hurtHelmet(p_21016_, p_21017_);
                p_21017_ *= 0.75F;
            }

            Entity entity1 = p_21016_.getEntity();
            if (entity1 != null) {
                if (entity1 instanceof LivingEntity) {
                    LivingEntity livingentity1 = (LivingEntity)entity1;
                    if (!p_21016_.is(DamageTypeTags.NO_ANGER)) {
                        this.setLastHurtByMob(livingentity1);
                    }
                }

                if (entity1 instanceof Player) {
                    Player player1 = (Player)entity1;
                    this.lastHurtByPlayerTime = 100;
                    this.lastHurtByPlayer = player1;
                } else if (entity1 instanceof TamableAnimal) {
                    TamableAnimal tamableEntity = (TamableAnimal)entity1;
                    if (tamableEntity.isTame()) {
                        this.lastHurtByPlayerTime = 100;
                        LivingEntity livingentity2 = tamableEntity.getOwner();
                        if (livingentity2 instanceof Player) {
                            Player player = (Player)livingentity2;
                            this.lastHurtByPlayer = player;
                        } else {
                            this.lastHurtByPlayer = null;
                        }
                    }
                }
            }

            if (flag1) {
                if (flag) {
                    this.level().broadcastEntityEvent(this, (byte)29);
                } else {
                    this.level().broadcastDamageEvent(this, p_21016_);
                }

                if (!p_21016_.is(DamageTypeTags.NO_IMPACT) && (!flag || p_21017_ > 0.0F)) {
                    this.markHurt();
                }

                if (entity1 != null && !p_21016_.is(DamageTypeTags.IS_EXPLOSION)) {
                    double d0 = entity1.getX() - this.getX();

                    double d1;
                    for(d1 = entity1.getZ() - this.getZ(); d0 * d0 + d1 * d1 < 1.0E-4; d1 = (Math.random() - Math.random()) * 0.01) {
                        d0 = (Math.random() - Math.random()) * 0.01;
                    }

                    this.knockback((double)0.4F, d0, d1);
                    if (!flag) {
                        this.indicateDamage(d0, d1);
                    }
                }
            }

            if (this.isDeadOrDying()) {
                if (!this.checkTotemDeathProtection(p_21016_)) {
                    SoundEvent soundevent = this.getDeathSound();
                    if (flag1 && soundevent != null) {
                        this.playSound(soundevent, this.getSoundVolume(), this.getVoicePitch());
                    }

                    this.die(p_21016_);
                }
            } else if (flag1) {
                this.playHurtSound(p_21016_);
            }

            boolean flag2 = !flag || p_21017_ > 0.0F;
            if (flag2) {
                this.lastDamageSource = p_21016_;
                this.lastDamageStamp = this.level().getGameTime();
            }

            if (this instanceof ServerPlayer) {
                CriteriaTriggers.ENTITY_HURT_PLAYER.trigger((ServerPlayer)this, p_21016_, f, p_21017_, flag);
                if (f1 > 0.0F && f1 < 3.4028235E37F) {
                    ((ServerPlayer)this).awardStat(Stats.CUSTOM.get(Stats.DAMAGE_BLOCKED_BY_SHIELD), Math.round(f1 * 10.0F));
                }
            }

            if (entity1 instanceof ServerPlayer) {
                CriteriaTriggers.PLAYER_HURT_ENTITY.trigger((ServerPlayer)entity1, this, p_21016_, f, p_21017_, flag);
            }

            return flag2;
        }
    }

    @Override
    public void knockback(double p_147241_, double p_147242_, double p_147243_) {
        LivingKnockBackEvent event = ForgeHooks.onLivingKnockBack(this, (float)p_147241_, p_147242_, p_147243_);
        if (!event.isCanceled()) {
            p_147241_ = (double)event.getStrength();
            p_147242_ = event.getRatioX();
            p_147243_ = event.getRatioZ();
            p_147241_ *= (double)1.0F - this.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            if (!(p_147241_ <= (double)0.0F)) {
                this.hasImpulse = true;
                Vec3 vec3 = this.getDeltaMovement();
                Vec3 vec31 = (new Vec3(p_147242_, (double)0.0F, p_147243_)).normalize().scale(p_147241_);
                this.setDeltaMovement(vec3.x / (double)2.0F - vec31.x, this.onGround() ? Math.min(0.4, vec3.y / (double)2.0F + p_147241_) : vec3.y, vec3.z / (double)2.0F - vec31.z);
            }

        }
    }


}
