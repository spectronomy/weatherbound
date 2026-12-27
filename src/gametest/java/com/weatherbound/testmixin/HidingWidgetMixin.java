package com.weatherbound.testmixin;

import com.weatherbound.OtherMods;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractWidget.class)
abstract class HidingWidgetMixin {
	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void weatherbound_test$hide(GuiGraphicsExtractor graphics, CallbackInfo info) {
		if (OtherMods.hideButtons) {
			info.cancel();
		}
	}
}
