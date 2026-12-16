package com.minamod.entity;

import com.minamod.Reg;
import com.minamod.game.MinaGame;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.UUID;

/**
 * Se ve igual que uno de tus amigos (usa su skin). Cuando un jugador lo ve dice "hola" en el chat,
 * camina hacia el y se convierte en monstruo al llegar.
 */
public class AmigoFalso extends PathfinderMob {
    private static final EntityDataAccessor<Optional<UUID>> FRIEND =
            SynchedEntityData.defineId(AmigoFalso.class, EntityDataSerializers.OPTIONAL_UUID);

    private int state = 0; // 0 esperando, 1 acercandose
    private String friendName = "Amigo";

    public AmigoFalso(EntityType<? extends AmigoFalso> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.FOLLOW_RANGE, 64.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(FRIEND, Optional.empty());
    }

    public UUID getFriend() {
        return entityData.get(FRIEND).orElse(null);
    }

    public String friendName() {
        return friendName;
    }

    public void setFriend(UUID id, String name) {
        entityData.set(FRIEND, Optional.ofNullable(id));
        friendName = name;
        setCustomName(net.minecraft.network.chat.Component.literal(name));
        setCustomNameVisible(false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 24.0f));
    }

    private boolean lookedAtBy(Player p) {
        Vec3 view = p.getViewVector(1.0f);
        Vec3 to = getEyePosition().subtract(p.getEyePosition()).normalize();
        return view.dot(to) > 0.6;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || tickCount % 5 != 0) return;
        ServerLevel sl = (ServerLevel) level();

        if (state == 0) {
            for (ServerPlayer p : sl.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(28),
                    pl -> pl.isAlive() && !pl.isSpectator())) {
                if (hasLineOfSight(p) && lookedAtBy(p)) {
                    state = 1;
                    MinaGame.friendHello(this, p);
                    break;
                }
            }
        } else {
            Player t = sl.getNearestPlayer(this, 64);
            if (t == null) return;
            getNavigation().moveTo(t, 1.2);
            if (distanceToSqr(t) < 20) transform(sl, t);
        }
    }

    private void transform(ServerLevel sl, Player target) {
        Monstruo m = Reg.MONSTRUO.get().create(sl);
        if (m == null) return;
        m.moveTo(getX(), getY(), getZ(), getYRot(), 0);
        m.setFriend(getFriend());
        m.setPersistenceRequired();
        sl.addFreshEntity(m);
        m.setTarget(target);
        sl.playSound(null, blockPosition(), SoundEvents.ZOMBIE_AMBIENT, SoundSource.HOSTILE, 1.5f, 0.5f);
        MinaGame.monsterAppears(m);
        discard();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putInt("State", state);
        t.putString("FName", friendName);
        UUID f = getFriend();
        if (f != null) t.putUUID("Friend", f);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        state = t.getInt("State");
        friendName = t.getString("FName");
        if (t.hasUUID("Friend")) entityData.set(FRIEND, Optional.of(t.getUUID("Friend")));
    }
}
