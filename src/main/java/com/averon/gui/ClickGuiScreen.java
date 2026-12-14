package com.averon.gui;

import com.averon.config.ClientSettings;
import com.averon.config.Config;
import com.averon.core.Category;
import com.averon.core.Module;
import com.averon.core.ModuleManager;
import com.averon.render.Render2D;
import com.averon.setting.BoolSetting;
import com.averon.setting.ModeSetting;
import com.averon.setting.NumberSetting;
import com.averon.setting.Setting;
import com.averon.setting.StringSetting;
import com.averon.util.Keys;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Меню-окно: заголовок (перетаскивается) с поиском и переключателем темы,
 * слева вкладки категорий, справа карточки модулей в две колонки.
 *
 * Мышь: ЛКМ по модулю — вкл/выкл, ПКМ или «···» — настройки.
 * Поиск работает только после клика ЛКМ по строке поиска (так бинд клавиш не попадает в поиск).
 */
public class ClickGuiScreen extends Screen {
    private static final Set<Module> expanded = new HashSet<>();
    private static final Map<Category, Double> scroll = new EnumMap<>(Category.class);
    private static Category selected = Category.COMBAT;
    private static String query = "";
    private static int wx = Integer.MIN_VALUE, wy = 0;

    private static final int T_MODULE = 0, T_BIND = 1, T_SETTING = 2, T_ROW = 3;
    private static final int BIND_H = 16, BOOL_H = 16, MODE_H = 16, NUM_H = 25;

    /** Строка страницы (Binds / Configs / Settings). */
    private static final class Row {
        String label = "";
        Supplier<String> value;
        Runnable left, right;
        boolean dim;
        String hint = "";
        Module bind;
    }

    private static List<String> cfgCache = new ArrayList<>();
    private static long cfgStamp;

    private static final class El {
        Row row;
        int type;
        Module module;
        Setting<?> setting;
        int x1, y1, x2, y2;
        int blockY2;
    }

    private final List<El> els = new ArrayList<>();
    private final List<Category> cats = new ArrayList<>();
    private final Map<Module, Double> fade = new HashMap<>();

    // геометрия окна
    private int winW, winH;
    private int cx1, cy1, cx2, cy2; // область контента
    private double maxScroll, contentH;
    private int searchX1, searchY1, searchX2, searchY2;
    private double orbCx, orbCy;

    // состояние
    private boolean searchFocused;
    private Module binding;
    private StringSetting editing;
    private int tabStep = 23, tabH = 20;
    private NumberSetting dragging;
    private El dragEl;
    private boolean draggingWin;
    private int dragOffX, dragOffY;
    private boolean orbOpen;
    private double orbT;
    private long lastNs = System.nanoTime();
    private String hoverDesc = "";

    public ClickGuiScreen() {
        super(Component.literal("AVERON"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        Config.save(ModuleManager.get());
    }

    // =====================================================================
    // Раскладка
    // =====================================================================
    private void layout() {
        els.clear();
        cats.clear();
        for (Category c : Category.values()) {
            if (c.kind != Category.Kind.NORMAL || !ModuleManager.get().byCategory(c).isEmpty()) cats.add(c);
        }
        if (!cats.contains(selected) && !cats.isEmpty()) selected = cats.get(0);

        winW = Math.min(this.width - 24, 540);
        winH = Math.min(this.height - 24, 360);
        if (wx == Integer.MIN_VALUE) {
            wx = (this.width - winW) / 2;
            wy = (this.height - winH) / 2;
        }
        wx = Math.max(0, Math.min(this.width - winW, wx));
        wy = Math.max(0, Math.min(this.height - winH, wy));

        cx1 = wx + Theme.SIDE_W + Theme.PAD;
        cx2 = wx + winW - Theme.PAD;
        cy1 = wy + Theme.TITLE_H + Theme.PAD;
        cy2 = wy + winH - Theme.PAD - 10;

        int availTabs = winH - Theme.TITLE_H - 10 - 22;
        tabStep = Math.max(14, Math.min(23, availTabs / Math.max(1, cats.size())));
        tabH = tabStep - 3;

        String q = query.toLowerCase();
        boolean page = selected.kind == Category.Kind.PAGE;
        int gap = 6;
        if (page) {
            int py = cy1;
            for (Row row : pageRows(selected)) {
                El e = new El();
                e.type = T_ROW;
                e.row = row;
                e.x1 = cx1;
                e.x2 = cx2;
                e.y1 = py;
                e.y2 = py + Theme.ROW_H;
                e.blockY2 = e.y2;
                els.add(e);
                py += Theme.ROW_H + Theme.ROW_GAP;
            }
            contentH = Math.max(0, py - cy1);
        } else {
        List<Module> list = new ArrayList<>();
        if (q.isEmpty()) {
            list.addAll(moduleListFor(selected));
        } else {
            for (Module m : ModuleManager.get().all()) {
                if (m.name.toLowerCase().contains(q) || m.description.toLowerCase().contains(q)) list.add(m);
            }
        }

        int colCount = (cx2 - cx1) >= 300 ? 2 : 1;
        int colW = (cx2 - cx1 - gap * (colCount - 1)) / colCount;
        int[] h = new int[colCount];
        for (int i = 0; i < colCount; i++) h[i] = cy1;

        for (Module m : list) {
            int ci = 0;
            for (int i = 1; i < colCount; i++) if (h[i] < h[ci]) ci = i;
            int x1 = cx1 + ci * (colW + gap);
            int x2 = x1 + colW;
            int cy = h[ci];

            El me = new El();
            me.type = T_MODULE;
            me.module = m;
            me.x1 = x1;
            me.x2 = x2;
            me.y1 = cy;
            me.y2 = cy + Theme.ROW_H;
            els.add(me);
            cy += Theme.ROW_H;

            if (expanded.contains(m)) {
                cy += 2;
                cy = addRow(T_BIND, m, null, x1 + 4, x2 - 4, cy, BIND_H);
                for (Setting<?> s : m.settings()) {
                    int hh = s instanceof NumberSetting ? NUM_H : s instanceof BoolSetting ? BOOL_H : MODE_H;
                    cy = addRow(T_SETTING, m, s, x1 + 4, x2 - 4, cy, hh);
                }
                cy += 3;
            }
            me.blockY2 = cy;
            h[ci] = cy + Theme.ROW_GAP;
        }

        int maxH = cy1;
        for (int v : h) maxH = Math.max(maxH, v);
        contentH = maxH - cy1;
        }
        maxScroll = Math.max(0, contentH - (cy2 - cy1));
        double sc = Math.max(0, Math.min(maxScroll, scroll.getOrDefault(selected, 0.0)));
        scroll.put(selected, sc);
        int off = (int) Math.round(sc);
        for (El e : els) {
            e.y1 -= off;
            e.y2 -= off;
            e.blockY2 -= off;
        }

        // поиск и орб
        searchX1 = wx + Theme.SIDE_W + Theme.PAD;
        searchX2 = searchX1 + Math.min(170, winW - Theme.SIDE_W - 120);
        searchY1 = wy + (Theme.TITLE_H - 16) / 2;
        searchY2 = searchY1 + 16;
        orbCx = searchX2 + 16;
        orbCy = wy + Theme.TITLE_H / 2.0;
    }

    private List<Module> moduleListFor(Category c) {
        ModuleManager mm = ModuleManager.get();
        if (c == Category.FAVORITES) {
            List<Module> out = new ArrayList<>();
            for (Module m : mm.all()) if (m.isFavorite()) out.add(m);
            return out;
        }
        if (c == Category.RECENT) return mm.recent();
        return mm.byCategory(c);
    }

    private static Row row(String label, Supplier<String> value, Runnable left, Runnable right, String hint) {
        Row r = new Row();
        r.label = label;
        r.value = value;
        r.left = left;
        r.right = right;
        r.hint = hint;
        return r;
    }

    private static Row planned(String label) {
        Row r = new Row();
        r.label = label;
        r.value = () -> "Planned";
        r.dim = true;
        r.hint = "Not implemented yet";
        return r;
    }

    private static final String[] THEME_NAMES = {"Black", "Gray", "White"};

    private List<Row> pageRows(Category c) {
        List<Row> rows = new ArrayList<>();
        ModuleManager mm = ModuleManager.get();
        switch (c) {
            case BINDS -> {
                for (Module m : mm.all()) {
                    Row r = new Row();
                    r.label = m.name;
                    r.bind = m;
                    r.hint = m.category.title + "  |  LMB: set key, RMB: clear";
                    rows.add(r);
                }
            }
            case CONFIGS -> {
                rows.add(row("Save as", () -> query.isBlank() ? "type a name in the search box" : query.trim(), () -> {
                    if (query.isBlank()) {
                        Notify.info("Type a config name in the search box first");
                    } else if (Config.saveNamed(mm, query)) {
                        Notify.info("Saved config: " + Config.clean(query));
                        query = "";
                        cfgStamp = 0;
                    } else {
                        Notify.info("Save failed");
                    }
                }, null, "Saves all settings, binds, favorites and HUD layouts"));
                rows.add(row("Export to clipboard", () -> "copy", () ->
                        Notify.info(Config.exportToClipboard(mm) ? "Config copied to clipboard" : "Export failed"),
                        null, "Copies the current config as JSON"));
                rows.add(row("Import from clipboard", () -> "paste", () -> {
                    Notify.info(Config.importFromClipboard(mm) ? "Config imported" : "Clipboard has no valid config");
                }, null, "Loads a config copied with Export"));
                rows.add(row("Reset all module settings", () -> "reset", () -> {
                    Config.resetAll(mm);
                    Notify.info("Module settings reset");
                }, null, "Settings go back to defaults; binds are kept"));
                long now = System.currentTimeMillis();
                if (now - cfgStamp > 1500) {
                    cfgCache = Config.list();
                    cfgStamp = now;
                }
                for (String n : cfgCache) {
                    rows.add(row(n, () -> "LMB load  |  RMB delete", () -> {
                        Notify.info(Config.loadNamed(mm, n) ? "Loaded config: " + n : "Load failed: " + n);
                    }, () -> {
                        Config.delete(n);
                        cfgStamp = 0;
                        Notify.info("Deleted config: " + n);
                    }, "Folder: .minecraft/config/averon"));
                }
            }
            case SETTINGS -> {
                rows.add(row("Theme", () -> THEME_NAMES[Math.floorMod(Theme.mode, 3)],
                        () -> Theme.apply((Theme.mode + 1) % 3),
                        () -> Theme.apply((Theme.mode + 2) % 3), "Menu colors: LMB next, RMB previous"));
                rows.add(row("Auto-save config", () -> ClientSettings.autoSave ? "ON" : "OFF",
                        () -> ClientSettings.autoSave = !ClientSettings.autoSave, null, "Saves averon.json every 5 minutes"));
                rows.add(row("Notifications", () -> ClientSettings.notifications ? "ON" : "OFF",
                        () -> ClientSettings.notifications = !ClientSettings.notifications, null, "Toast when a module is toggled"));
                rows.add(row("Reset HUD positions", () -> "reset", () -> {
                    HudLayout.resetAll();
                    Notify.info("HUD positions reset");
                }, null, "Current layout slot only"));
                rows.add(row("Reset all module settings", () -> "reset", () -> {
                    Config.resetAll(mm);
                    Notify.info("Module settings reset");
                }, null, "Settings go back to defaults; binds are kept"));
                rows.add(planned("Language"));
                rows.add(planned("UI scale"));
                rows.add(planned("Background blur"));
                rows.add(planned("Theme editor"));
            }
            default -> { }
        }
        return rows;
    }

    private int tabY(int i) {
        return wy + Theme.TITLE_H + 10 + i * tabStep;
    }

    private int addRow(int type, Module m, Setting<?> s, int x1, int x2, int y, int h) {
        El e = new El();
        e.type = type;
        e.module = m;
        e.setting = s;
        e.x1 = x1;
        e.x2 = x2;
        e.y1 = y;
        e.y2 = y + h;
        els.add(e);
        return y + h;
    }

    private boolean inClip(El e, double mx, double my) {
        return my >= cy1 && my <= cy2 && mx >= e.x1 && mx < e.x2 && my >= e.y1 && my < e.y2;
    }

    // =====================================================================
    // Рендер
    // =====================================================================
    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
        Render2D r = new Render2D(g);
        layout();

        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - lastNs) / 1_000_000_000.0);
        lastNs = now;
        orbT += ((orbOpen ? 1.0 : 0.0) - orbT) * (1.0 - Math.exp(-14.0 * dt));
        if (Math.abs(orbT - (orbOpen ? 1.0 : 0.0)) < 0.002) orbT = orbOpen ? 1.0 : 0.0;

        r.rect(0, 0, this.width, this.height, Theme.DIM_OVERLAY);

        // ---- окно ----
        r.roundRect(wx, wy, wx + winW, wy + winH, 8, Theme.BORDER);
        r.roundRect(wx + 1, wy + 1, wx + winW - 1, wy + winH - 1, 7, Theme.WIN_BG);
        // заголовок
        r.roundRect(wx + 1, wy + 1, wx + winW - 1, wy + Theme.TITLE_H, 7, Theme.TITLE_BG);
        r.rect(wx + 1, wy + Theme.TITLE_H - 8, wx + winW - 1, wy + Theme.TITLE_H, Theme.TITLE_BG);
        r.rect(wx + 1, wy + Theme.TITLE_H, wx + winW - 1, wy + Theme.TITLE_H + 1, Theme.BORDER);
        // сайдбар
        r.roundRect(wx + 1, wy + Theme.TITLE_H + 1, wx + Theme.SIDE_W, wy + winH - 1, 7, Theme.SIDEBAR_BG);
        r.rect(wx + Theme.SIDE_W - 8, wy + Theme.TITLE_H + 1, wx + Theme.SIDE_W, wy + winH - 1, Theme.SIDEBAR_BG);
        r.rect(wx + Theme.SIDE_W, wy + Theme.TITLE_H + 1, wx + Theme.SIDE_W + 1, wy + winH - 1, Theme.BORDER);
        r.rect(wx + 1, wy + Theme.TITLE_H + 1, wx + Theme.SIDE_W, wy + Theme.TITLE_H + 8, Theme.SIDEBAR_BG);

        int fh = r.fontHeight();
        r.text(Theme.CLIENT_NAME, wx + 14, wy + (Theme.TITLE_H - fh) / 2 + 1, Theme.TEXT);

        drawTabs(r, mx, my);

        // ---- контент ----
        hoverDesc = "";
        r.scissor(cx1 - 2, cy1, cx2 + 2, cy2);
        for (El e : els) {
            if (e.y2 < cy1 - 2 || e.y1 > cy2 + 2) continue;
            drawEl(r, e, mx, my, dt);
        }
        r.endScissor();

        if (maxScroll > 0) {
            int tx = cx2 + 3, th = cy2 - cy1;
            r.rect(tx, cy1, tx + 2, cy2, Theme.SLIDER_TRACK);
            int thumbH = Math.max(14, (int) (th * (th / contentH)));
            double p = scroll.getOrDefault(selected, 0.0) / maxScroll;
            int ty = cy1 + (int) ((th - thumbH) * p);
            r.rect(tx, ty, tx + 2, ty + thumbH, Theme.TEXT_DIM);
        }

        // подпись (описание модуля под курсором)
        if (!hoverDesc.isEmpty()) r.text(hoverDesc, cx1, wy + winH - Theme.PAD - 8, Theme.TEXT_DIM);

        drawSearch(r);
        drawOrb(r);
    }

    private void drawTabs(Render2D r, int mx, int my) {
        int fh = r.fontHeight();
        for (int i = 0; i < cats.size(); i++) {
            Category c = cats.get(i);
            int x1 = wx + 7, x2 = wx + Theme.SIDE_W - 7;
            int y1 = tabY(i), y2 = y1 + tabH;
            boolean active = c == selected && (query.isEmpty() || c.kind == Category.Kind.PAGE);
            boolean hover = mx >= x1 && mx < x2 && my >= y1 && my < y2;
            if (active) r.roundRect(x1, y1, x2, y2, 5, Theme.TAB_ACTIVE);
            else if (hover) r.roundRect(x1, y1, x2, y2, 5, Theme.ROW_HOVER);
            if (active) r.roundRect(x1, y1 + 3, x1 + 2, y2 - 3, 1, Theme.ACCENT);
            r.text(c.title, x1 + 9, y1 + (tabH - fh) / 2 + 1, active ? Theme.TEXT : Theme.TEXT_ROW);

            int on = 0;
            if (c.kind != Category.Kind.PAGE) {
                for (Module m : moduleListFor(c)) if (m.isEnabled() && m.toggleable()) on++;
            }
            if (on > 0) {
                String n = String.valueOf(on);
                r.text(n, x2 - r.textWidth(n) - 6, y1 + (tabH - fh) / 2 + 1, Theme.TEXT_DIM);
            }
        }
        r.text("R-Shift: close", wx + 12, wy + winH - Theme.PAD - 8, Theme.TEXT_DIM);
    }

    private void drawEl(Render2D r, El e, int mx, int my, double dt) {
        boolean hover = inClip(e, mx, my);
        int fh = r.fontHeight();
        switch (e.type) {
            case T_MODULE -> {
                Module m = e.module;
                double f = fade.getOrDefault(m, m.isEnabled() ? 1.0 : 0.0);
                f += ((m.isEnabled() ? 1.0 : 0.0) - f) * (1.0 - Math.exp(-16.0 * dt));
                fade.put(m, f);

                int bg = Render2D.lerpColor(Theme.ROW_OFF, Theme.ROW_ON, f);
                if (hover) bg = Render2D.lerpColor(bg, Theme.ROW_HOVER, f > 0.5 ? 0.0 : 0.8);
                boolean open = expanded.contains(m);
                int bottom = open ? e.blockY2 : e.y2;
                r.roundRect(e.x1, e.y1, e.x2, bottom, Theme.RADIUS, bg);
                if (open) r.roundRect(e.x1 + 2, e.y2, e.x2 - 2, bottom - 2, 3, Theme.BLOCK_BG);

                int ty = e.y1 + (Theme.ROW_H - fh) / 2 + 1;
                int nameX = e.x1 + 7;
                if (m.isFavorite()) {
                    r.circle(e.x1 + 7, e.y1 + Theme.ROW_H / 2.0, 2, Theme.ACCENT);
                    nameX += 8;
                }
                r.text(m.name, nameX, ty, Render2D.lerpColor(Theme.TEXT_ROW, Theme.TEXT, f));
                String dots = "···";
                r.text(dots, e.x2 - r.textWidth(dots) - 6, ty, Theme.TEXT_DIM);
                if (hover) hoverDesc = m.description + "  |  MMB: favorite";
            }
            case T_ROW -> {
                Row rw = e.row;
                boolean hv = inClip(e, mx, my);
                r.roundRect(e.x1, e.y1, e.x2, e.y2, Theme.RADIUS, hv && !rw.dim ? Theme.ROW_HOVER : Theme.ROW_OFF);
                int ty = e.y1 + (Theme.ROW_H - fh) / 2 + 1;
                r.text(rw.label, e.x1 + 7, ty, rw.dim ? Theme.TEXT_DIM : Theme.TEXT);
                String v;
                if (rw.bind != null) v = binding == rw.bind ? "press a key..." : Keys.name(rw.bind.getKey());
                else v = rw.value == null ? "" : rw.value.get();
                r.text(v, e.x2 - r.textWidth(v) - 7, ty, rw.dim ? Theme.TEXT_DIM : Theme.ACCENT);
                if (hv) hoverDesc = rw.hint;
            }
            case T_BIND -> {
                int ty = e.y1 + (BIND_H - fh) / 2 + 1;
                r.text("Bind", e.x1 + 4, ty, Theme.TEXT_ROW);
                String v = binding == e.module ? "press a key..." : Keys.name(e.module.getKey());
                r.text(v, e.x2 - r.textWidth(v) - 4, ty, binding == e.module ? Theme.ACCENT : Theme.TEXT_DIM);
            }
            case T_SETTING -> {
                Setting<?> s = e.setting;
                if (s instanceof BoolSetting b) {
                    int ty = e.y1 + (BOOL_H - fh) / 2 + 1;
                    r.text(b.name, e.x1 + 4, ty, Theme.TEXT_ROW);
                    int tx2 = e.x2 - 4, tx1 = tx2 - 20;
                    r.roundRect(tx1, e.y1 + 3, tx2, e.y1 + 13, 5, b.get() ? Theme.ACCENT : Theme.SLIDER_TRACK);
                    int kx = b.get() ? tx2 - 9 : tx1 + 1;
                    r.circle(kx + 4, e.y1 + 8, 4, Theme.KNOB);
                } else if (s instanceof ModeSetting m) {
                    int ty = e.y1 + (MODE_H - fh) / 2 + 1;
                    r.text(m.name, e.x1 + 4, ty, Theme.TEXT_ROW);
                    String v = m.get();
                    r.text(v, e.x2 - r.textWidth(v) - 4, ty, Theme.ACCENT);
                } else if (s instanceof StringSetting st) {
                    int ty = e.y1 + (MODE_H - fh) / 2 + 1;
                    r.text(st.name, e.x1 + 4, ty, Theme.TEXT_ROW);
                    boolean ed = editing == st;
                    String v = st.get();
                    if (ed && (System.currentTimeMillis() / 500) % 2 == 0) v += "|";
                    int maxW = (e.x2 - e.x1) - r.textWidth(st.name) - 20;
                    while (v.length() > 1 && r.textWidth(v) > maxW) v = v.substring(1);
                    r.text(v, e.x2 - r.textWidth(v) - 4, ty, ed ? Theme.TEXT : Theme.ACCENT);
                } else if (s instanceof NumberSetting n) {
                    r.text(n.name, e.x1 + 4, e.y1 + 3, Theme.TEXT_ROW);
                    String v = n.display();
                    r.text(v, e.x2 - r.textWidth(v) - 4, e.y1 + 3, Theme.TEXT);
                    int sx1 = e.x1 + 4, sx2 = e.x2 - 4, sy = e.y1 + 17;
                    r.roundRect(sx1, sy, sx2, sy + 3, 1, Theme.SLIDER_TRACK);
                    int fill = (int) ((sx2 - sx1) * n.progress());
                    r.roundRect(sx1, sy, sx1 + Math.max(1, fill), sy + 3, 1, Theme.SLIDER_FILL);
                    r.circle(sx1 + fill, sy + 1.5, 3.5, Theme.KNOB);
                }
            }
            default -> {}
        }
    }

    private void drawSearch(Render2D r) {
        r.roundRect(searchX1, searchY1, searchX2, searchY2, 5, searchFocused ? Theme.ACCENT : Theme.BORDER);
        r.roundRect(searchX1 + 1, searchY1 + 1, searchX2 - 1, searchY2 - 1, 4, Theme.SEARCH_BG);
        int ty = searchY1 + (16 - r.fontHeight()) / 2 + 1;
        if (query.isEmpty() && !searchFocused) {
            r.text(selected == Category.CONFIGS ? "Имя конфига" : "Поиск", searchX1 + 7, ty, Theme.TEXT_DIM);
        } else {
            boolean caret = searchFocused && (System.currentTimeMillis() / 500) % 2 == 0;
            r.text(query + (caret ? "|" : ""), searchX1 + 7, ty, Theme.TEXT);
        }
    }

    // ---- переключатель темы ----
    private static final int[][] SWATCH = {
            {0xFF0A0A0D, 0xFF202026}, // чёрный
            {0xFF6A6A74, 0xFF8A8A94}, // серый
            {0xFFF6F6FA, 0xFFD6D6DE}  // белый
    };

    private static int shade(double u) {
        double v = 0.5 - 0.5 * Math.cos(2.0 * Math.PI * u);
        int level = (int) Math.round(0x12 + v * (0xEE - 0x12));
        return 0xFF000000 | (level << 16) | (level << 8) | level;
    }

    private void drawOrb(Render2D r) {
        double step = 18.0;
        double pillW = 18.0 + orbT * (step * 3 + 4);
        double x1 = orbCx - 9, x2 = x1 + pillW;
        if (orbT > 0.01) {
            r.roundRect((int) x1 - 1, (int) (orbCy - 10), (int) Math.round(x2) + 1, (int) (orbCy + 10), 10, Theme.BORDER);
            r.roundRect((int) x1, (int) (orbCy - 9), (int) Math.round(x2), (int) (orbCy + 9), 9, Theme.SEARCH_BG);
        }
        // кружки-цвета
        if (orbT > 0.25) {
            double rad = 6.0 * Math.min(1.0, (orbT - 0.25) / 0.75);
            for (int i = 0; i < 3; i++) {
                double cx = orbCx + step * (i + 1);
                if (cx + rad > x2) continue;
                boolean cur = Theme.mode == i;
                r.circle(cx, orbCy, rad + 1.5, cur ? Theme.ACCENT : Theme.BORDER);
                r.circle(cx, orbCy, rad, SWATCH[i][0], SWATCH[i][1]);
            }
        }
        // переливающийся шарик (чёрный → серый → белый)
        double t = (System.currentTimeMillis() % 5000L) / 5000.0;
        r.circle(orbCx, orbCy, 8.5, Theme.BORDER);
        r.circle(orbCx, orbCy, 7.0, shade(t), shade(t + 0.22));
    }

    // =====================================================================
    // Ввод
    // =====================================================================
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        int button = event.button();
        StringSetting editBefore = editing;
        editing = null;

        // --- тема ---
        if (Math.hypot(mx - orbCx, my - orbCy) <= 9 && button == 0) {
            orbOpen = !orbOpen;
            searchFocused = false;
            binding = null;
            return true;
        }
        if (orbOpen && orbT > 0.8) {
            for (int i = 0; i < 3; i++) {
                double cx = orbCx + 18.0 * (i + 1);
                if (Math.hypot(mx - cx, my - orbCy) <= 8 && button == 0) {
                    Theme.apply(i);
                    orbOpen = false;
                    return true;
                }
            }
        }
        orbOpen = false;

        // --- поиск: активируется только ЛКМ по строке ---
        boolean onSearch = mx >= searchX1 && mx < searchX2 && my >= searchY1 && my < searchY2;
        if (onSearch) {
            if (button == 0) {
                searchFocused = true;
                binding = null;
            } else if (button == 1) {
                query = "";
            }
            return true;
        }
        searchFocused = false;

        // --- перетаскивание окна ---
        boolean inWin = mx >= wx && mx < wx + winW && my >= wy && my < wy + winH;
        if (inWin && my < wy + Theme.TITLE_H && button == 0) {
            draggingWin = true;
            dragOffX = (int) mx - wx;
            dragOffY = (int) my - wy;
            binding = null;
            return true;
        }

        // --- вкладки ---
        for (int i = 0; i < cats.size(); i++) {
            int x1 = wx + 7, x2 = wx + Theme.SIDE_W - 7;
            int y1 = tabY(i), y2 = y1 + tabH;
            if (mx >= x1 && mx < x2 && my >= y1 && my < y2) {
                selected = cats.get(i);
                query = "";
                binding = null;
                return true;
            }
        }

        // --- элементы ---
        Module bindBefore = binding;
        binding = null;
        for (int k = els.size() - 1; k >= 0; k--) {
            El e = els.get(k);
            if (!inClip(e, mx, my)) continue;
            if (e.type == T_MODULE) {
                boolean onDots = mx >= e.x2 - 22;
                if (button == 2) {
                    e.module.setFavorite(!e.module.isFavorite());
                } else if (button == 1 || onDots || !e.module.toggleable()) {
                    if (!expanded.remove(e.module)) expanded.add(e.module);
                    ModuleManager.get().touch(e.module);
                } else if (button == 0) {
                    e.module.toggle();
                    ModuleManager.get().touch(e.module);
                }
                return true;
            }
            if (e.type == T_ROW) {
                Row rw = e.row;
                if (rw.bind != null) {
                    if (button == 0) binding = (bindBefore == rw.bind) ? null : rw.bind;
                    else if (button == 1) rw.bind.setKey(-1);
                    return true;
                }
                if (rw.dim) return true;
                if (button == 0 && rw.left != null) rw.left.run();
                else if (button == 1 && rw.right != null) rw.right.run();
                return true;
            }
            if (e.type == T_BIND) {
                binding = (bindBefore == e.module) ? null : e.module;
                return true;
            }
            Setting<?> s = e.setting;
            if (s instanceof BoolSetting b) b.toggle();
            else if (s instanceof ModeSetting m) m.cycle(button == 1 ? -1 : 1);
            else if (s instanceof StringSetting st) editing = (editBefore == st) ? null : st;
            else if (s instanceof NumberSetting n) {
                dragging = n;
                dragEl = e;
                setFromMouse(mx);
            }
            return true;
        }
        if (inWin) return true;
        return super.mouseClicked(event, doubleClick);
    }

    private void setFromMouse(double mx) {
        if (dragging == null || dragEl == null) return;
        int x1 = dragEl.x1 + 4, x2 = dragEl.x2 - 4;
        double t = Math.max(0, Math.min(1, (mx - x1) / (double) (x2 - x1)));
        dragging.set(dragging.min + (dragging.max - dragging.min) * t);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (draggingWin) {
            wx = (int) event.x() - dragOffX;
            wy = (int) event.y() - dragOffY;
            return true;
        }
        if (dragging != null) {
            setFromMouse(event.x());
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = null;
        dragEl = null;
        draggingWin = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (mx >= cx1 && mx < cx2 + 6 && my >= cy1 && my < cy2) {
            double cur = scroll.getOrDefault(selected, 0.0);
            scroll.put(selected, Math.max(0, Math.min(maxScroll, cur - scrollY * 16)));
            return true;
        }
        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();

        // 0) редактируется текстовая настройка
        if (editing != null) {
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                String v = editing.get();
                if (!v.isEmpty()) editing.set(v.substring(0, v.length() - 1));
            } else if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                editing = null;
            }
            return true;
        }

        // 1) ожидаем клавишу для бинда: она НЕ попадает в поиск
        if (binding != null) {
            if (key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE) binding.setKey(-1);
            else if (key != GLFW.GLFW_KEY_ESCAPE) binding.setKey(key);
            binding = null;
            return true;
        }

        // 2) поиск в фокусе
        if (searchFocused) {
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                searchFocused = false;
            } else if (key == GLFW.GLFW_KEY_BACKSPACE) {
                if (!query.isEmpty()) query = query.substring(0, query.length() - 1);
                scroll.put(selected, 0.0);
            }
            return true;
        }

        // 3) обычный режим
        if (key == ModuleManager.GUI_KEY) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (editing != null) {
            int c0 = event.codepoint();
            if (c0 >= 32 && c0 != 127) editing.set(editing.get() + new String(Character.toChars(c0)));
            return true;
        }
        if (binding != null || !searchFocused) return true; // символы идут в поиск только при фокусе
        int cp = event.codepoint();
        if (cp < 32 || cp == 127) return true;
        if (query.length() < 24) {
            query += new String(Character.toChars(cp));
            scroll.put(selected, 0.0);
        }
        return true;
    }
}
