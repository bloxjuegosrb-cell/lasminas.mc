package com.minamod.client;

import com.minamod.MinaMod;
import com.minamod.entity.AmigoFalso;
import com.minamod.entity.Monstruo;
import com.minamod.entity.NpcMina;
import com.minamod.entity.Vagoneta;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.MinecartModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.ZombieRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Zombie;

import java.util.UUID;

public class Renderers {
    private static ResourceLocation tex(String name) {
        return new ResourceLocation(MinaMod.ID, "textures/entity/" + name + ".png");
    }

    /** Skin real del amigo si esta conectado; si no, una skin por defecto. */
    static ResourceLocation skin(UUID id) {
        ClientPacketListener cp = Minecraft.getInstance().getConnection();
        if (cp != null && id != null) {
            PlayerInfo pi = cp.getPlayerInfo(id);
            if (pi != null) return pi.getSkinLocation();
        }
        return DefaultPlayerSkin.getDefaultSkin(id == null ? Util.NIL_UUID : id);
    }

    public static class VagonetaRenderer extends EntityRenderer<Vagoneta> {
        private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/minecart.png");
        private final MinecartModel<Vagoneta> model;

        public VagonetaRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            shadowRadius = 0.5f;
            model = new MinecartModel<>(ctx.bakeLayer(ModelLayers.MINECART));
        }

        @Override
        public void render(Vagoneta e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
            ps.pushPose();
            ps.translate(0.0, 0.375, 0.0);
            ps.mulPose(Axis.YP.rotationDegrees(180.0f - yaw));
            ps.scale(-1.0f, -1.0f, 1.0f);
            model.setupAnim(e, 0f, 0f, -0.1f, 0f, 0f);
            VertexConsumer vc = buf.getBuffer(model.renderType(TEXTURE));
            model.renderToBuffer(ps, vc, light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
            ps.popPose();
            super.render(e, yaw, pt, ps, buf, light);
        }

        @Override
        public ResourceLocation getTextureLocation(Vagoneta e) {
            return TEXTURE;
        }
    }

    public static class NpcRenderer extends MobRenderer<NpcMina, HumanoidModel<NpcMina>> {
        public NpcRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f);
        }

        @Override
        public ResourceLocation getTextureLocation(NpcMina e) {
            return switch (e.kind()) {
                case 0 -> tex("tendero");
                case 1 -> tex("capataz");
                default -> tex("ascensorista");
            };
        }
    }

    public static class AmigoRenderer extends MobRenderer<AmigoFalso, HumanoidModel<AmigoFalso>> {
        public AmigoRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f);
        }

        @Override
        public ResourceLocation getTextureLocation(AmigoFalso e) {
            return skin(e.getFriend());
        }
    }

    public static class MonstruoRenderer extends ZombieRenderer {
        public MonstruoRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
        }

        @Override
        public ResourceLocation getTextureLocation(Zombie z) {
            if (z instanceof Monstruo m && m.getFriend() != null) return skin(m.getFriend());
            return tex("monstruo");
        }
    }
}
