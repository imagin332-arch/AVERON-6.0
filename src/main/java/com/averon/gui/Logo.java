package com.averon.gui;

import com.averon.render.Render2D;

/**
 * Логотип AVERON, нарисованный пикселями (шрифт не нужен — поэтому его можно показывать
 * даже на экране загрузки, когда ресурсы ещё грузятся). Размер: 35 x 7 «пикселей».
 */
public final class Logo {
    private Logo() {}

    private static final String[][] GLYPHS = {
            // A
            {".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"},
            // V
            {"#...#", "#...#", "#...#", "#...#", "#...#", ".#.#.", "..#.."},
            // E
            {"#####", "#....", "#....", "####.", "#....", "#....", "#####"},
            // R
            {"####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#"},
            // O
            {".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."},
            // N
            {"#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#", "#...#"}
    };

    private static final int COLS = 6 * 5 + 5;

    public static int width(int px) { return COLS * px; }

    public static int height(int px) { return 7 * px; }

    /**
     * @param px      размер одного пикселя логотипа (целое число экранных пикселей)
     * @param time    секунды для анимации блика
     * @param alpha   общая прозрачность 0..1
     * @param shimmer бегущий блик
     */
    public static void draw(Render2D r, int x, int y, int px, double time, double alpha, boolean shimmer) {
        int shadow = Math.max(1, px / 3);
        for (int pass = 0; pass < 2; pass++) {
            for (int gi = 0; gi < GLYPHS.length; gi++) {
                String[] g = GLYPHS[gi];
                for (int row = 0; row < 7; row++) {
                    for (int col = 0; col < 5; col++) {
                        if (g[row].charAt(col) != '#') continue;
                        int cx = gi * 6 + col;
                        int rx = x + cx * px;
                        int ry = y + row * px;
                        if (pass == 0) {
                            r.rect(rx + shadow, ry + shadow, rx + px + shadow, ry + px + shadow,
                                    Render2D.alpha(0xFF1B1430, 0.65 * alpha));
                        } else {
                            double u = cx / (double) (COLS - 1);
                            int base = Render2D.lerpColor(0xFFC9B8FF, 0xFF7FD6FF, u);
                            if (shimmer) {
                                double pos = ((time * 0.45) % 1.6) - 0.3;
                                double glow = Math.max(0, 1.0 - Math.abs(pos - u) / 0.12);
                                base = Render2D.lerpColor(base, 0xFFFFFFFF, glow * 0.9);
                            }
                            r.rect(rx, ry, rx + px, ry + px, Render2D.alpha(base, alpha));
                        }
                    }
                }
            }
        }
    }
}
