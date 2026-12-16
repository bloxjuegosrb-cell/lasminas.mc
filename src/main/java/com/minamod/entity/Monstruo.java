package com.minamod.entity;

import com.minamod.voice.VoiceServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.UUID;

/** Monstruo con la cara (skin) de un amigo. Ataca a todos los jugadores y repite voces grabadas. */
public class Monstruo extends Zombie {
    private static final EntityDataAccessor<Optional<UUID>> FRIEND =
            SynchedEntityData.defineId(Monstruo.class, EntityDataSerializers.OPTIONAL_UUID);

    private int nextVoice = 200;

    public Monstruo(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttrs() {
        return Zombie.createAttributes()
                .add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.MOVEMENT_SPEED, 0.29)
                .add(Attributes.ATTACK_DAMAGE, 5.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(FRIEND, Optional.empty());
    }

    public UUID getFriend() {
        return entityData.get(FRIEND).orElse(null);
    }

    public void setFriend(UUID id) {
        entityData.set(FRIEND, Optional.ofNullable(id));
    }

    @Override
    protected boolean isSunSensitive() {
        return false;
    }

    @Override
    protected boolean convertsInWater() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && --nextVoice <= 0) {
            nextVoice = 200 + random.nextInt(300);
            VoiceServer.replay(this, getFriend());
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        UUID f = getFriend();
        if (f != null) t.putUUID("Friend", f);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        if (t.hasUUID("Friend")) entityData.set(FRIEND, Optional.of(t.getUUID("Friend")));
    }
}
