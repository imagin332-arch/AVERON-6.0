package com.averon.modules.interfacemod;

import com.averon.core.Category;
import com.averon.core.Module;
import com.averon.setting.BoolSetting;

/** Настройки главного меню AVERON (вкладка Interface). Всегда «включён», только раскрывается. */
public class MainMenuModule extends Module {
    public static MainMenuModule INSTANCE;

    public final BoolSetting animation = add(new BoolSetting("Animation", true));
    public final BoolSetting sparks = add(new BoolSetting("Sparks", true));
    public final BoolSetting mascot = add(new BoolSetting("Star mascot", true));
    public final BoolSetting logoShimmer = add(new BoolSetting("Logo shimmer", true));
    public final BoolSetting version = add(new BoolSetting("Show version", true));
    public final BoolSetting watermark = add(new BoolSetting("Watermark", true));

    public MainMenuModule() {
        super("Main Menu", "Look of the AVERON title screen.", Category.INTERFACE);
        alwaysOn();
        INSTANCE = this;
    }

    private static boolean on(BoolSetting s) {
        return INSTANCE == null || s.get();
    }

    public static boolean animation() { return INSTANCE == null || INSTANCE.animation.get(); }
    public static boolean sparks() { return INSTANCE == null || INSTANCE.sparks.get(); }
    public static boolean mascot() { return INSTANCE == null || INSTANCE.mascot.get(); }
    public static boolean shimmer() { return INSTANCE == null || INSTANCE.logoShimmer.get(); }
    public static boolean version() { return INSTANCE == null || INSTANCE.version.get(); }
    public static boolean watermark() { return INSTANCE == null || INSTANCE.watermark.get(); }
}
