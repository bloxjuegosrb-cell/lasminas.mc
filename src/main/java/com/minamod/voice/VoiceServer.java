package com.minamod.voice;

import com.minamod.Net;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.PacketDistributor;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Chat de voz por proximidad integrado en el mod (sin otros mods).
 * Audio: 8 kHz, 16 bit, mono. Cada vez que alguien habla se guarda un "clip" que despues
 * los monstruos repiten con voz grave.
 */
public class VoiceServer {
    public static final double RANGE = 32.0;
    private static final Random RND = new Random();
    private static final Map<UUID, List<byte[]>> CURRENT = new HashMap<>();
    private static final Map<UUID, List<byte[]>> CLIPS = new HashMap<>();

    public static void clear() {
        CURRENT.clear();
        CLIPS.clear();
    }

    public static void onFrame(ServerPlayer p, byte[] data, boolean last) {
        if (data.length > 0 && data.length <= 2048) {
            ServerLevel sl = p.serverLevel();
            for (ServerPlayer o : sl.players()) {
                if (o != p && o.distanceToSqr(p) <= RANGE * RANGE) {
                    Net.CH.send(PacketDistributor.PLAYER.with(() -> o), new Net.VoiceDown(p.getUUID(), data));
                }
            }
            List<byte[]> cur = CURRENT.computeIfAbsent(p.getUUID(), k -> new ArrayList<>());
            cur.add(data);
            if (cur.size() >= 100) finish(p.getUUID()); // 4 segundos maximo por clip
        }
        if (last) finish(p.getUUID());
    }

    private static void finish(UUID id) {
        List<byte[]> cur = CURRENT.remove(id);
        if (cur == null || cur.size() < 14) return; // menos de ~0.5 s: se descarta
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] f : cur) out.write(f, 0, f.length);
        List<byte[]> store = CLIPS.computeIfAbsent(id, k -> new ArrayList<>());
        if (store.size() >= 6) store.remove(RND.nextInt(store.size()));
        store.add(out.toByteArray());
    }

    /** Elige un clip: del jugador preferido si tiene, si no de cualquiera. */
    private static byte[] pick(UUID prefer) {
        if (prefer != null) {
            List<byte[]> l = CLIPS.get(prefer);
            if (l != null && !l.isEmpty()) return l.get(RND.nextInt(l.size()));
        }
        List<byte[]> all = new ArrayList<>();
        for (List<byte[]> l : CLIPS.values()) all.addAll(l);
        return all.isEmpty() ? null : all.get(RND.nextInt(all.size()));
    }

    /** Hace que el monstruo "hable" con una voz grabada, audible para los jugadores cercanos. */
    public static void replay(Entity source, UUID prefer) {
        if (!(source.level() instanceof ServerLevel sl)) return;
        byte[] clip = pick(prefer);
        if (clip == null) return;
        for (ServerPlayer o : sl.players()) {
            if (o.distanceToSqr(source) <= 48 * 48) {
                Net.CH.send(PacketDistributor.PLAYER.with(() -> o), new Net.MonsterVoice(source.getId(), clip));
            }
        }
    }
}
