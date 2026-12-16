package com.minamod.game;

import com.minamod.MinaMod;
import com.minamod.Net;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Estamina 0-100. Correr la gasta (~9 s), saltar cuesta un poco, caminar la regenera lento
 * y estar quieto la regenera rapido. Si llega a 0 quedas "cansado" (lento) hasta recuperar 25.
 */
@Mod.EventBusSubscriber(modid = MinaMod.ID)
public class Stamina {
    private static class St {
        float s = 100f;
        boolean ex = false;
        double lx, lz;
        boolean init = false;
        float sent = -1f;
        boolean sentEx = false;
    }

    private static final Map<UUID, St> M = new HashMap<>();

    public static void clear() {
        M.clear();
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        St st = M.computeIfAbsent(p.getUUID(), k -> new St());
        if (!st.init) {
            st.lx = p.getX();
            st.lz = p.getZ();
            st.init = true;
        }
        double dx = p.getX() - st.lx, dz = p.getZ() - st.lz;
        st.lx = p.getX();
        st.lz = p.getZ();
        boolean moving = Math.sqrt(dx * dx + dz * dz) > 0.02;
        boolean sprint = p.isSprinting() && moving;

        if (p.isCreative() || p.isSpectator()) {
            st.s = 100f;
            st.ex = false;
        } else if (sprint) {
            st.s -= 0.55f;
        } else if (!moving) {
            st.s += 1.0f;
        } else {
            st.s += 0.35f;
        }
        st.s = Math.max(0f, Math.min(100f, st.s));
        if (st.s <= 0f) st.ex = true;
        if (st.ex && st.s >= 25f) st.ex = false;

        if (st.ex) {
            p.setSprinting(false);
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, 1, false, false, false));
        }
        if (Math.abs(st.s - st.sent) >= 1f || st.ex != st.sentEx) {
            st.sent = st.s;
            st.sentEx = st.ex;
            Net.CH.send(PacketDistributor.PLAYER.with(() -> p), new Net.Stam(st.s, st.ex));
        }
    }

    @SubscribeEvent
    public static void onJump(LivingEvent.LivingJumpEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && !p.isCreative()) {
            St st = M.computeIfAbsent(p.getUUID(), k -> new St());
            st.s = Math.max(0f, st.s - 6f);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        M.remove(e.getEntity().getUUID());
    }
}
