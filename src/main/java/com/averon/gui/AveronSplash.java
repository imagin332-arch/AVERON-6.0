package com.averon.gui;

import com.averon.render.Render2D;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Фирменная заставка загрузки AVERON. Рисуется поверх ванильного экрана загрузки
 * (см. mixin/LoadingOverlayMixin): логотип + индикатор реального прогресса загрузки ресурсов.
 * Ничего, кроме заливки прямоугольников, не использует — шрифты в этот момент ещё могут грузиться.
 */
public final class AveronSplash {
    private AveronSplash() {}

    private static long startMs = -1;
    private static float shown;

    public static void draw(GuiGraphicsExtractor g, float progress, long fadeOutStart) {
        try {
            long now = System.currentTimeMillis();
            if (startMs < 0) startMs = now;
            double t = (now - startMs) / 1000.0;

            double a = 1.0;
            float target = Math.max(0f, Math.min(1f, progress));
            if (fadeOutStart > -1) {
                a = 1.0 - Math.max(0.0, Math.min(1.0, (now - fadeOutStart) / 700.0));
                target = 1f;
            }
            shown += (target - shown) * 0.12f;
            if (a <= 0.003) return;

            Render2D r = new Render2D(g);
            int w = r.width(), h = r.height();
            r.rect(0, 0, w, h, Render2D.alpha(0xFF05040C, a));

            // мерцающие звёзды (детерминированно, без Random)
            for (int i = 0; i < 70; i++) {
                int sx = (int) ((i * 7919L) % Math.max(1, w));
                int sy = (int) ((i * 104729L) % Math.max(1, h));
                double tw = 0.5 + 0.5 * Math.sin(t * (0.8 + (i % 5) * 0.5) + i);
                int s = (i % 9 == 0) ? 2 : 1;
                r.rect(sx, sy, sx + s, sy + s, Render2D.alpha(0xFFFFFFFF, a * (0.15 + 0.6 * tw)));
            }

            int px = Math.max(2, Math.min(7, w / 80));
            int lw = Logo.width(px), lh = Logo.height(px);
            int lx = (w - lw) / 2;
            int ly = h / 2 - lh / 2 - 12;
            Logo.draw(r, lx, ly, px, t, a, true);

            // индикатор загрузки
            int bw = Math.max(120, Math.min(w - 40, lw + 40));
            int bh = 4;
            int bx = (w - bw) / 2;
            int by = ly + lh + 22;
            r.roundRect(bx, by, bx + bw, by + bh, 2, Render2D.alpha(0xFF1A1830, a));
            int fill = (int) Math.round(bw * Math.max(0f, Math.min(1f, shown)));
            if (fill > 0) {
                r.roundRect(bx, by, bx + Math.max(3, fill), by + bh, 2, Render2D.alpha(0xFF8C7CFF, a));
                int hx = bx + fill;
                r.rect(Math.max(bx, hx - 10), by, hx, by + bh, Render2D.alpha(0xFFFFFFFF, a * 0.55));
            }
        } catch (Throwable t) {
            // заставка никогда не должна ронять игру
        }
    }
}
