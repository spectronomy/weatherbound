package com.weatherbound.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.weatherbound.SnowyTooltip;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TooltipRenderUtil.class)
abstract class TooltipRenderUtilMixin {
	@Inject(method = "extractTooltipBackground", at = @At("TAIL"))
	private static void weatherbound$extractSnow(CallbackInfo info, @Local(argsOnly = true) GuiGraphicsExtractor graphics,
			@Local(argsOnly = true, ordinal = 0) int x, @Local(argsOnly = true, ordinal = 1) int y,
			@Local(argsOnly = true, ordinal = 2) int width, @Local(argsOnly = true, ordinal = 3) int height) {
		SnowyTooltip.extract(graphics, x, y, width, height);
	}
}
