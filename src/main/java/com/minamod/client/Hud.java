package com.minamod.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.gui.overlay.ForgeGui;

public class Hud {
    private static final String[] BOLT = {
            "....XXX.",
            "...XXX..",
            "..XXX...",
            ".XXXXXX.",
            "...XXX..",
            "..XXX...",
            ".XXX....",
            ".XX....."
    };

    private static void bolt(GuiGraphics g, int x, int y, int color) {
        for (int r = 0; r < 8; r++)
            for (int c = 0; c < 8; c++)
                if (BOLT[r].charAt(c) == 'X') g.fill(x + c * 2, y + r * 2, x + c * 2 + 2, y + r * 2 + 2, color);
    }

    public static void render(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;

        // ----- estamina (derecha) -----
        int bw = 8, bh = 80, bx = w - 18, by = h / 2 - 40;
        float f = Math.max(0f, Math.min(1f, ClientState.stamina / 100f));
        int fill = (int) (bh * f);
        boolean blink = (mc.player.tickCount / 4) % 2 == 0;
        int col = ClientState.exhausted ? (blink ? 0xFFFF2020 : 0xFF801010)
                : f > 0.5f ? 0xFF35E05A : f > 0.25f ? 0xFFFFD02E : 0xFFFF4040;
        g.fill(bx - 1, by - 1, bx + bw + 1, by + bh + 1, 0xAA000000);
        g.fill(bx, by + bh - fill, bx + bw, by + bh, col);
        bolt(g, bx - 4, by - 20, col);
        if (ClientState.exhausted) {
            g.drawString(mc.font, "Cansado", bx - 38, by + bh + 4, 0xFFFF5555, true);
        }

        // ----- microfono / grabando (izquierda) -----
        int mx = 8, my = h / 2 - 20;
        g.fill(mx - 2, my - 2, mx + 50, my + 38, 0x99000000);
        boolean rec = ClientVoice.ptt;
        int dot = rec ? (blink ? 0xFFFF0000 : 0xFF990000) : 0xFF777777;
        g.fill(mx + 2, my + 2, mx + 9, my + 9, dot);
        g.drawString(mc.font, rec ? "REC" : "MIC", mx + 13, my + 2, rec ? 0xFFFF5555 : 0xFFAAAAAA, true);
        g.drawString(mc.font, "[" + ClientSetup.TALK.getTranslatedKeyMessage().getString() + "]", mx + 2, my + 14, 0xFFCCCCCC, false);
        g.fill(mx + 2, my + 28, mx + 46, my + 33, 0xFF222222);
        int lv = (int) (44 * (rec ? ClientVoice.level : 0f));
        g.fill(mx + 2, my + 28, mx + 2 + lv, my + 33, lv > 34 ? 0xFFFF4040 : 0xFF35E05A);
        if (ClientVoice.started && !ClientVoice.micOk) {
            g.drawString(mc.font, "Sin microfono", mx, my + 42, 0xFFFF5555, true);
        }
    }
}
