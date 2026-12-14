package com.averon.gui;

import com.averon.config.ClientSettings;
import com.averon.render.Render2D;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

/** Небольшие всплывающие уведомления в правом нижнем углу. */
public final class Notify {
    private Notify() {}

    private static final class Toast {
        final String text;
        final long born;

        Toast(String text, long born) {
            this.text = text;
            this.born = born;
        }
    }

    private static final List<Toast> TOASTS = new ArrayList<>();
    private static final long LIFE = 2600;

    /** Уведомление о переключении модуля (учитывает настройку Notifications). */
    public static void moduleToggled(String name, boolean on) {
        if (!ClientSettings.notifications) return;
        add(name + (on ? " enabled" : " disabled"));
    }

    /** Информационное сообщение (показывается всегда). */
    public static void info(String text) {
        add(text);
    }

    private static void add(String text) {
        if (Minecraft.getInstance().player == null) return;
        TOASTS.add(new Toast(text, System.currentTimeMillis()));
        while (TOASTS.size() > 5) TOASTS.remove(0);
    }

    public static void render(Render2D r, int sw, int sh) {
        if (TOASTS.isEmpty()) return;
        long now = System.currentTimeMillis();
        TOASTS.removeIf(t -> now - t.born > LIFE);
        int fh = r.fontHeight();
        int h = fh + 6;
        int y = sh - 52;
        for (int i = TOASTS.size() - 1; i >= 0; i--) {
            Toast t = TOASTS.get(i);
            long age = now - t.born;
            double in = Math.min(1.0, age / 180.0);
            double out = Math.min(1.0, (LIFE - age) / 400.0);
            double a = Math.max(0, Math.min(in, out));
            int w = r.textWidth(t.text) + 14;
            int x = sw - w - 6 + (int) Math.round((1.0 - in) * 14);
            r.setAlpha(a);
            r.rect(x, y, x + w, y + h, 0xB0000000);
            r.rect(x, y, x + 2, y + h, Theme.HUD_ACCENT);
            r.text(t.text, x + 7, y + 3, 0xFFFFFFFF);
            r.setAlpha(1.0);
            y -= h + 3;
        }
    }
}
