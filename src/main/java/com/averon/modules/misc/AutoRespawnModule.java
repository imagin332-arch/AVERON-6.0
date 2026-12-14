package com.averon.modules.misc;

import com.averon.core.Category;
import com.averon.core.Module;
import com.averon.setting.NumberSetting;

/** Автоматически нажимает «Возродиться» после смерти (то же, что нажать кнопку вручную). */
public class AutoRespawnModule extends Module {
    private final NumberSetting delay = add(new NumberSetting("Delay (ticks)", 10, 0, 100, 1));
    private int ticks;

    public AutoRespawnModule() {
        super("AutoRespawn", "Respawns automatically after you die.", Category.MISC);
    }

    @Override
    public void onEnable() {
        ticks = 0;
    }

    @Override
    public void onTick() {
        var p = mc.player;
        if (p == null) return;
        if (p.isDeadOrDying()) {
            if (++ticks >= delay.i()) {
                p.respawn();
                ticks = 0;
            }
        } else {
            ticks = 0;
        }
    }
}
