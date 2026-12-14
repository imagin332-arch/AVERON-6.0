package com.averon.mixin;

import com.averon.gui.AveronSplash;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Фирменная заставка загрузки: рисуется ПОВЕРХ ванильной (после её отрисовки), логика загрузки не меняется.
 * Цель указана строкой и require = 0: если в этой версии игры класс/метод/поля называются иначе,
 * миксин просто не применится (в логе будет предупреждение), игра запустится как обычно.
 */
@Mixin(targets = "net.minecraft.client.gui.screens.LoadingOverlay")
public abstract class LoadingOverlayMixin {
    @Shadow
    private float currentProgress;

    @Shadow
    private long fadeOutStart;

    @Inject(method = "extractRenderState", at = @At("TAIL"), require = 0)
    private void averon$splash(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        AveronSplash.draw(graphics, currentProgress, fadeOutStart);
    }
}
