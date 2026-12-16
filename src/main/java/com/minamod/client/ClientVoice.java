package com.minamod.client;

import com.minamod.MinaMod;
import com.minamod.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

/** Microfono (captura), voz de otros jugadores y voz de los monstruos. Solo cliente. */
public class ClientVoice {
    static final AudioFormat FMT = new AudioFormat(8000f, 16, 1, true, false);
    private static final int FRAME = 640; // 40 ms

    public static volatile boolean ptt = false;
    public static volatile boolean micOk = false;
    public static volatile boolean started = false;
    public static volatile float level = 0f;
    private static final ConcurrentLinkedQueue<byte[]> OUT = new ConcurrentLinkedQueue<>();

    // ---------- captura ----------
    private static void startCapture() {
        if (started) return;
        started = true;
        Thread t = new Thread(() -> {
            try {
                DataLine.Info info = new DataLine.Info(TargetDataLine.class, FMT);
                TargetDataLine line = (TargetDataLine) AudioSystem.getLine(info);
                line.open(FMT, FRAME * 8);
                line.start();
                micOk = true;
                byte[] buf = new byte[FRAME];
                boolean was = false;
                while (true) {
                    int n = line.read(buf, 0, FRAME);
                    if (n <= 0) continue;
                    int peak = 0;
                    for (int i = 0; i + 1 < n; i += 2) {
                        int v = (short) ((buf[i] & 0xFF) | (buf[i + 1] << 8));
                        peak = Math.max(peak, Math.abs(v));
                    }
                    level = Math.min(1f, peak / 16000f);
                    if (ptt) {
                        OUT.add(Arrays.copyOf(buf, n));
                        was = true;
                    } else if (was) {
                        OUT.add(new byte[0]);
                        was = false;
                    }
                }
            } catch (Throwable ex) {
                micOk = false;
                MinaMod.LOG.error("No se pudo abrir el microfono", ex);
            }
        }, "mina-microfono");
        t.setDaemon(true);
        t.start();
    }

    public static void tick(Minecraft mc) {
        boolean down = ClientSetup.TALK.isDown() && mc.player != null && mc.screen == null;
        ptt = down;
        if (down && !started) startCapture();
        if (OUT.size() > 100) OUT.clear();
        byte[] b;
        while ((b = OUT.poll()) != null) {
            if (mc.player == null) continue;
            if (b.length == 0) Net.CH.sendToServer(new Net.VoiceUp(new byte[0], true));
            else Net.CH.sendToServer(new Net.VoiceUp(b, false));
        }
    }

    // ---------- reproduccion de otros jugadores ----------
    private static class Spk {
        SourceDataLine line;
        FloatControl gain;
    }

    private static final Map<UUID, Spk> SPEAKERS = new HashMap<>();

    private static Spk speaker(UUID id) {
        return SPEAKERS.computeIfAbsent(id, k -> {
            Spk s = new Spk();
            try {
                s.line = AudioSystem.getSourceDataLine(FMT);
                s.line.open(FMT, 16000);
                s.line.start();
                if (s.line.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                    s.gain = (FloatControl) s.line.getControl(FloatControl.Type.MASTER_GAIN);
                }
            } catch (Throwable ex) {
                s.line = null;
            }
            return s;
        });
    }

    private static float setGain(FloatControl g, float vol) {
        if (g == null) return vol;
        float db = (float) (20.0 * Math.log10(Math.max(0.03f, vol)));
        g.setValue(Math.max(g.getMinimum(), Math.min(g.getMaximum(), db)));
        return vol;
    }

    public static void onFrame(UUID id, byte[] data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        Spk s = speaker(id);
        if (s.line == null) return;
        Player p = mc.level.getPlayerByUUID(id);
        float vol = 0.6f;
        if (p != null) vol = Math.max(0.05f, 1f - (float) mc.player.distanceTo(p) / 32f);
        vol *= mc.options.getSoundSourceVolume(SoundSource.PLAYERS);
        setGain(s.gain, vol);
        if (s.line.available() >= data.length) s.line.write(data, 0, data.length);
    }

    // ---------- voz del monstruo (grave y lenta) ----------
    private static final AtomicInteger ACTIVE = new AtomicInteger();

    public static void playMonster(int entityId, byte[] pcm) {
        if (ACTIVE.get() >= 3) return;
        ACTIVE.incrementAndGet();
        Thread t = new Thread(() -> {
            SourceDataLine l = null;
            try {
                AudioFormat f = new AudioFormat(6000f, 16, 1, true, false);
                l = AudioSystem.getSourceDataLine(f);
                l.open(f, 8000);
                l.start();
                FloatControl g = l.isControlSupported(FloatControl.Type.MASTER_GAIN)
                        ? (FloatControl) l.getControl(FloatControl.Type.MASTER_GAIN) : null;
                for (int off = 0; off < pcm.length; off += 1600) {
                    Minecraft mc = Minecraft.getInstance();
                    float vol = 0.7f;
                    if (mc.level != null && mc.player != null) {
                        Entity e = mc.level.getEntity(entityId);
                        if (e != null) vol = Math.max(0.05f, 1f - (float) mc.player.distanceTo(e) / 48f);
                    }
                    vol *= mc.options.getSoundSourceVolume(SoundSource.HOSTILE);
                    setGain(g, vol);
                    l.write(pcm, off, Math.min(1600, pcm.length - off));
                }
                l.drain();
            } catch (Throwable ex) {
                // sin audio disponible: no pasa nada
            } finally {
                if (l != null) l.close();
                ACTIVE.decrementAndGet();
            }
        }, "mina-voz-monstruo");
        t.setDaemon(true);
        t.start();
    }
}
