package com.minamod.entity;

import com.minamod.Economy;
import com.minamod.game.MinaGame;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/** Vagoneta: se agarra con Shift + clic derecho, se abre con clic derecho. */
public class Vagoneta extends Entity {
    public final SimpleContainer inv = new SimpleContainer(27);
    private UUID carrier;

    // entrega por el mini ascensor
    public int away = 0;
    public int pay = 0;
    public int zoneTicks = 0;
    public Vec3 backPos = Vec3.ZERO;

    public Vagoneta(EntityType<? extends Vagoneta> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag t) {
        inv.fromTag(t.getList("Items", 10));
        away = t.getInt("Away");
        pay = t.getInt("Pay");
        backPos = new Vec3(t.getDouble("Bx"), t.getDouble("By"), t.getDouble("Bz"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {
        t.put("Items", inv.createTag());
        t.putInt("Away", away);
        t.putInt("Pay", pay);
        t.putDouble("Bx", backPos.x);
        t.putDouble("By", backPos.y);
        t.putDouble("Bz", backPos.z);
    }

    @Override
    public boolean isPickable() {
        return isAlive();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    public boolean isCarried() {
        return carrier != null;
    }

    public double value() {
        double v = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty()) v += Economy.unitPrice(s.getItem()) * s.getCount();
        }
        return v;
    }

    private int itemCount() {
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) n += inv.getItem(i).getCount();
        return n;
    }

    @Override
    public InteractionResult interact(Player p, InteractionHand hand) {
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (away > 0) return InteractionResult.CONSUME;
        if (carrier != null && !carrier.equals(p.getUUID())) {
            p.displayClientMessage(Component.literal("§eOtro jugador la esta llevando."), true);
            return InteractionResult.CONSUME;
        }
        if (p.isSecondaryUseActive()) {
            carrier = (carrier == null) ? p.getUUID() : null;
            p.displayClientMessage(Component.literal(carrier != null
                    ? "§aLlevas la vagoneta. Shift + clic derecho para soltarla."
                    : "§7Soltaste la vagoneta."), true);
            return InteractionResult.CONSUME;
        }
        p.openMenu(new SimpleMenuProvider((id, pi, pl) -> ChestMenu.threeRows(id, pi, inv), Component.literal("Vagoneta")));
        return InteractionResult.CONSUME;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;

        // subiendo / bajando en el mini ascensor
        if (away > 0) {
            away--;
            setDeltaMovement(Vec3.ZERO);
            if (away == 0) {
                setPos(backPos.x, backPos.y, backPos.z);
                setNoGravity(false);
                if (pay > 0) MinaGame.spawnBills(level(), backPos, pay);
                pay = 0;
            }
            return;
        }

        if (tickCount % 10 == 0) {
            setCustomName(Component.literal("§6Vagoneta §a$" + Math.round(value())));
            setCustomNameVisible(true);
        }

        if (carrier != null) {
            Player p = level().getPlayerByUUID(carrier);
            boolean ok = p != null && p.isAlive() && !p.isSpectator();
            if (!ok) {
                carrier = null;
            } else {
                Vec3 look = p.getLookAngle();
                Vec3 flat = new Vec3(look.x, 0, look.z);
                if (flat.lengthSqr() > 1.0E-4) flat = flat.normalize();
                setPos(p.getX() + flat.x * 1.5, p.getY() + 0.1, p.getZ() + flat.z * 1.5);
                setYRot(p.getYRot());
                setDeltaMovement(Vec3.ZERO);
                fallDistance = 0;
                int weight = itemCount() >= 200 ? 1 : 0;
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, weight, false, false, false));
                return;
            }
        }

        // gravedad simple
        Vec3 dm = getDeltaMovement().add(0, -0.04, 0);
        move(MoverType.SELF, dm);
        dm = getDeltaMovement().multiply(0.6, 0.98, 0.6);
        if (onGround()) dm = new Vec3(dm.x, 0, dm.z);
        setDeltaMovement(dm);
    }
}
