package com.averon.modules.misc;

import com.averon.core.Category;
import com.averon.core.Module;
import com.averon.setting.NumberSetting;

/** Приближение: временно уменьшает FOV, при выключении возвращает прежнее значение. */
public class ZoomModule extends Module {
    private final NumberSetting zoomFov = add(new NumberSetting("Zoom FOV", 30, 30, 70, 1));
    private int origFov = -1;
    private int applied = -1;

    public ZoomModule() {
        super("Zoom", "Narrow field of view for looking far away. Toggle with a bind.", Category.MISC);
    }

    @Override
    public void onEnable() {
        origFov = mc.options.fov().get();
        applied = -1;
    }

    @Override
    public void onTick() {
        int target = zoomFov.i();
        if (target != applied) {
            mc.options.fov().set(target);
            applied = target;
        }
    }

    @Override
    public void onDisable() {
        if (origFov > 0) mc.options.fov().set(origFov);
        origFov = -1;
        applied = -1;
    }
}
