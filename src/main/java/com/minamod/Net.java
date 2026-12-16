package com.minamod;

import com.minamod.client.ClientState;
import com.minamod.client.ClientVoice;
import com.minamod.voice.VoiceServer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.UUID;
import java.util.function.Supplier;

public class Net {
    private static final String V = "1";
    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(MinaMod.ID, "main"), () -> V, V::equals, V::equals);

    public static void init() {
        int i = 0;
        CH.messageBuilder(VoiceUp.class, i++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(VoiceUp::enc).decoder(VoiceUp::new).consumerMainThread(VoiceUp::handle).add();
        CH.messageBuilder(VoiceDown.class, i++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(VoiceDown::enc).decoder(VoiceDown::new).consumerMainThread(VoiceDown::handle).add();
        CH.messageBuilder(MonsterVoice.class, i++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(MonsterVoice::enc).decoder(MonsterVoice::new).consumerMainThread(MonsterVoice::handle).add();
        CH.messageBuilder(Stam.class, i++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Stam::enc).decoder(Stam::new).consumerMainThread(Stam::handle).add();
    }

    /** Cliente -> servidor: un fragmento de microfono (8 kHz, 16 bit, mono). */
    public static class VoiceUp {
        public final byte[] data;
        public final boolean last;

        public VoiceUp(byte[] data, boolean last) {
            this.data = data;
            this.last = last;
        }

        public VoiceUp(FriendlyByteBuf b) {
            this.data = b.readByteArray(2048);
            this.last = b.readBoolean();
        }

        public void enc(FriendlyByteBuf b) {
            b.writeByteArray(data);
            b.writeBoolean(last);
        }

        public void handle(Supplier<NetworkEvent.Context> c) {
            ServerPlayer p = c.get().getSender();
            if (p != null) VoiceServer.onFrame(p, data, last);
            c.get().setPacketHandled(true);
        }
    }

    /** Servidor -> cliente: voz de otro jugador cercano. */
    public static class VoiceDown {
        public final UUID speaker;
        public final byte[] data;

        public VoiceDown(UUID speaker, byte[] data) {
            this.speaker = speaker;
            this.data = data;
        }

        public VoiceDown(FriendlyByteBuf b) {
            this.speaker = b.readUUID();
            this.data = b.readByteArray(2048);
        }

        public void enc(FriendlyByteBuf b) {
            b.writeUUID(speaker);
            b.writeByteArray(data);
        }

        public void handle(Supplier<NetworkEvent.Context> c) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientVoice.onFrame(speaker, data));
            c.get().setPacketHandled(true);
        }
    }

    /** Servidor -> cliente: el monstruo repite una frase grabada. */
    public static class MonsterVoice {
        public final int entityId;
        public final byte[] pcm;

        public MonsterVoice(int entityId, byte[] pcm) {
            this.entityId = entityId;
            this.pcm = pcm;
        }

        public MonsterVoice(FriendlyByteBuf b) {
            this.entityId = b.readInt();
            this.pcm = b.readByteArray(200000);
        }

        public void enc(FriendlyByteBuf b) {
            b.writeInt(entityId);
            b.writeByteArray(pcm);
        }

        public void handle(Supplier<NetworkEvent.Context> c) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientVoice.playMonster(entityId, pcm));
            c.get().setPacketHandled(true);
        }
    }

    /** Servidor -> cliente: estamina actual. */
    public static class Stam {
        public final float value;
        public final boolean exhausted;

        public Stam(float value, boolean exhausted) {
            this.value = value;
            this.exhausted = exhausted;
        }

        public Stam(FriendlyByteBuf b) {
            this.value = b.readFloat();
            this.exhausted = b.readBoolean();
        }

        public void enc(FriendlyByteBuf b) {
            b.writeFloat(value);
            b.writeBoolean(exhausted);
        }

        public void handle(Supplier<NetworkEvent.Context> c) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
                ClientState.stamina = value;
                ClientState.exhausted = exhausted;
            });
            c.get().setPacketHandled(true);
        }
    }
}
