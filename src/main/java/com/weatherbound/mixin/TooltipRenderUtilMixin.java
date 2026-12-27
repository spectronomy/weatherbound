package com.weatherbound.mixin;

import com.weatherbound.SnowyTooltip;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TooltipRenderUtil.class)
abstract class TooltipRenderUtilMixin {
	@Inject(method = "extractTooltipBackground", at = @At("TAIL"))
	private static void weatherbound$extractSnow(GuiGraphicsExtractor graphics, int x, int y, int width, int height, Identifier style, CallbackInfo info) {
		SnowyTooltip.extract(graphics, x, y, width, height);
	}
}
