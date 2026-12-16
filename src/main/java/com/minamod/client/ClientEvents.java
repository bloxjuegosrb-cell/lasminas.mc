package com.minamod.client;

import com.minamod.MinaMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = MinaMod.ID, value = Dist.CLIENT)
public class ClientEvents {

    @SubscribeEvent
    public static void clientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        ClientVoice.tick(Minecraft.getInstance());
    }

    /** Al correr el cuerpo se inclina hacia adelante; cansado, respira pesado (sube y baja). */
    @SubscribeEvent
    public static void renderPlayerPre(RenderPlayerEvent.Pre e) {
        Player p = e.getEntity();
        PoseStack ps = e.getPoseStack();
        float t = p.tickCount + e.getPartialTick();
        boolean me = p == Minecraft.getInstance().player;
        if (p.isSprinting() && !p.isSwimming() && p.getVehicle() == null) {
            float yaw = Mth.lerp(e.getPartialTick(), p.yBodyRotO, p.yBodyRot);
            ps.mulPose(Axis.YP.rotationDegrees(-yaw));
            ps.mulPose(Axis.XP.rotationDegrees(14f));
            ps.mulPose(Axis.YP.rotationDegrees(yaw));
        }
        if (me && ClientState.exhausted) {
            ps.translate(0.0, Math.sin(t * 0.5) * 0.015, 0.0);
        }
    }

    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        float t = mc.player.tickCount + (float) e.getPartialTick();
        if (mc.player.isSprinting()) {
            e.setRoll(e.getRoll() + Mth.sin(t * 0.45f) * 0.9f);
            e.setPitch(e.getPitch() + Mth.sin(t * 0.9f) * 0.25f);
        }
        if (ClientState.exhausted) {
            e.setPitch(e.getPitch() + Mth.sin(t * 0.25f) * 0.8f);
        }
    }
}
