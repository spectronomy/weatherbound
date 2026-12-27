package com.weatherbound.mixin;

import com.weatherbound.Snowfall;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The main menu has no background of the usual kind, only a panorama that it draws along with its buttons.
@Mixin(TitleScreen.class)
abstract class TitleScreenMixin {
	@Inject(method = "extractRenderState", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
			target = "Lnet/minecraft/client/gui/screens/TitleScreen;extractPanorama(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
	private void weatherbound$extractBehind(GuiGraphicsExtractor graphics, CallbackInfo info) {
		Snowfall.extractBehind((Screen) (Object) this, graphics);
	}
}
