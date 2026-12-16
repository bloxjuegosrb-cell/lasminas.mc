package com.minamod;

import com.minamod.game.MinaGame;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class ModItems {

    public static void lore(ItemStack s, String... lines) {
        CompoundTag display = s.getOrCreateTagElement("display");
        ListTag l = new ListTag();
        for (String t : lines) {
            l.add(StringTag.valueOf(Component.Serializer.toJson(
                    Component.literal(t).withStyle(Style.EMPTY.withItalic(false).withColor(ChatFormatting.GRAY)))));
        }
        display.put("Lore", l);
    }

    public static ItemStack named(ItemStack s, String name, ChatFormatting col) {
        s.setHoverName(Component.literal(name).withStyle(Style.EMPTY.withItalic(false).withColor(col)));
        return s;
    }

    /** Taladro: hace el agujero en la mena para poner la dinamita. */
    public static class Taladro extends Item {
        public Taladro(Properties p) {
            super(p);
        }

        @Override
        public InteractionResult useOn(UseOnContext c) {
            Level l = c.getLevel();
            Player p = c.getPlayer();
            BlockPos pos = c.getClickedPos();
            if (l.isClientSide || p == null) return InteractionResult.SUCCESS;
            if (!MinaGame.inMine(pos) || !MinaGame.ORE.containsKey(l.getBlockState(pos).getBlock())) {
                p.displayClientMessage(Component.literal("§eUsa el taladro sobre una mena dentro de la mina."), true);
                return InteractionResult.CONSUME;
            }
            if (MinaGame.DRILLED.contains(pos)) {
                p.displayClientMessage(Component.literal("§eYa tiene agujero. Ponle dinamita."), true);
                return InteractionResult.CONSUME;
            }
            MinaGame.DRILLED.add(pos.immutable());
            ServerLevel sl = (ServerLevel) l;
            sl.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.8f, 1.6f);
            sl.sendParticles(ParticleTypes.CRIT, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, 14, .35, .35, .35, .05);
            c.getItemInHand().hurtAndBreak(1, p, pl -> pl.broadcastBreakEvent(c.getHand()));
            p.displayClientMessage(Component.literal("§aAgujero hecho. Ahora ponle dinamita."), true);
            return InteractionResult.CONSUME;
        }
    }

    /** Dinamita: explota una mena con agujero (10 unidades) o limpia escombros. */
    public static class Dinamita extends Item {
        public Dinamita(Properties p) {
            super(p);
        }

        @Override
        public InteractionResult useOn(UseOnContext c) {
            Level l = c.getLevel();
            Player p = c.getPlayer();
            BlockPos pos = c.getClickedPos();
            if (l.isClientSide || p == null) return InteractionResult.SUCCESS;
            if (!MinaGame.inMine(pos)) {
                p.displayClientMessage(Component.literal("§eLa dinamita solo se usa dentro de la mina."), true);
                return InteractionResult.CONSUME;
            }
            var block = l.getBlockState(pos).getBlock();
            boolean rubble = MinaGame.RUBBLE.contains(block);
            boolean hole = MinaGame.ORE.containsKey(block) && MinaGame.DRILLED.contains(pos);
            if (!rubble && !hole) {
                String m = MinaGame.ORE.containsKey(block)
                        ? "§ePrimero haz un agujero con el taladro."
                        : "§eUsala sobre una mena con agujero o sobre escombros.";
                p.displayClientMessage(Component.literal(m), true);
                return InteractionResult.CONSUME;
            }
            if (!p.getAbilities().instabuild) c.getItemInHand().shrink(1);
            MinaGame.addFuse((ServerLevel) l, pos.immutable(), rubble);
            p.displayClientMessage(Component.literal("§c¡Dinamita puesta! Corre, explota en 3 segundos."), true);
            return InteractionResult.CONSUME;
        }
    }

    /** Pistola: usa municion, dispara un rayo instantaneo de 40 bloques. */
    public static class Pistola extends Item {
        public Pistola(Properties p) {
            super(p);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            ItemStack gun = p.getItemInHand(hand);
            if (level.isClientSide) return InteractionResultHolder.sidedSuccess(gun, true);
            if (p.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(gun);
            if (!p.getAbilities().instabuild && !takeAmmo(p)) {
                level.playSound(null, p.blockPosition(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 1f, 1.2f);
                p.displayClientMessage(Component.literal("§cSin municion."), true);
                return InteractionResultHolder.fail(gun);
            }
            p.getCooldowns().addCooldown(this, 12);
            ServerLevel sl = (ServerLevel) level;
            sl.playSound(null, p.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.2f, 1.5f);
            Vec3 eye = p.getEyePosition();
            Vec3 look = p.getLookAngle();
            Vec3 end = eye.add(look.scale(40));
            BlockHitResult bhr = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            double max = bhr.getType() == HitResult.Type.MISS ? 40 : bhr.getLocation().distanceTo(eye);
            Vec3 stop = eye.add(look.scale(max));
            AABB box = p.getBoundingBox().expandTowards(look.scale(max)).inflate(1);
            EntityHitResult ehr = ProjectileUtil.getEntityHitResult(p, eye, stop, box,
                    (Entity e) -> !e.isSpectator() && e.isPickable() && e != p, max * max);
            Vec3 impact = stop;
            if (ehr != null) {
                impact = ehr.getLocation();
                ehr.getEntity().hurt(level.damageSources().playerAttack(p), 7.0f);
            }
            int steps = (int) (impact.distanceTo(eye) * 2);
            for (int i = 2; i < steps; i += 2) {
                Vec3 q = eye.add(look.scale(i / 2.0));
                sl.sendParticles(ParticleTypes.CRIT, q.x, q.y - 0.1, q.z, 1, 0, 0, 0, 0);
            }
            sl.sendParticles(ParticleTypes.SMOKE, impact.x, impact.y, impact.z, 4, .1, .1, .1, .01);
            return InteractionResultHolder.sidedSuccess(gun, false);
        }

        private static boolean takeAmmo(Player p) {
            for (ItemStack s : p.getInventory().items) {
                if (s.getItem() == Reg.MUNICION.get()) {
                    s.shrink(1);
                    return true;
                }
            }
            return false;
        }
    }

    /** Totem de reanimacion: revive a un companero que esta en modo espectador. */
    public static class Totem extends Item {
        public Totem(Properties p) {
            super(p);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            ItemStack st = p.getItemInHand(hand);
            if (level.isClientSide || !(p instanceof ServerPlayer sp)) return InteractionResultHolder.sidedSuccess(st, level.isClientSide);
            ServerPlayer dead = null;
            for (ServerPlayer o : sp.server.getPlayerList().getPlayers()) {
                if (o != sp && o.getTags().contains(MinaGame.DEAD)) {
                    dead = o;
                    break;
                }
            }
            if (dead == null) {
                sp.displayClientMessage(Component.literal("§eNadie necesita reanimacion."), true);
                return InteractionResultHolder.fail(st);
            }
            ServerLevel sl = sp.serverLevel();
            Vec3 look = sp.getLookAngle();
            Vec3 at = sp.position().add(look.x * 2, 0, look.z * 2);
            dead.removeTag(MinaGame.DEAD);
            dead.setGameMode(GameType.SURVIVAL);
            dead.teleportTo(sl, at.x, at.y, at.z, sp.getYRot() + 180f, 0f);
            dead.setHealth(10f);
            dead.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 1));
            sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, at.x, at.y + 1, at.z, 40, .4, .8, .4, .3);
            sl.playSound(null, BlockPos.containing(at), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1f, 1f);
            sp.server.getPlayerList().broadcastSystemMessage(
                    Component.literal("§a" + dead.getGameProfile().getName() + " volvio a la vida gracias a " + sp.getGameProfile().getName()), false);
            if (!sp.getAbilities().instabuild) st.shrink(1);
            return InteractionResultHolder.sidedSuccess(st, false);
        }
    }
}
