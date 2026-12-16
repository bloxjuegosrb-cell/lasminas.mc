package com.minamod.client;

import com.minamod.MinaMod;
import com.minamod.Reg;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = MinaMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    /** Tecla de hablar (mantener). Se puede cambiar en Controles. */
    public static final KeyMapping TALK = new KeyMapping("key.minamod.talk",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_U, "key.categories.minamod");

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent e) {
        e.register(TALK);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(Reg.VAGONETA.get(), Renderers.VagonetaRenderer::new);
        e.registerEntityRenderer(Reg.NPC.get(), Renderers.NpcRenderer::new);
        e.registerEntityRenderer(Reg.AMIGO.get(), Renderers.AmigoRenderer::new);
        e.registerEntityRenderer(Reg.MONSTRUO.get(), Renderers.MonstruoRenderer::new);
    }

    @SubscribeEvent
    public static void overlays(RegisterGuiOverlaysEvent e) {
        e.registerAboveAll("minamod_hud", Hud::render);
    }
}
