package com.weatherbound.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.weatherbound.Snowfall;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The main menu has no background of the usual kind, only a panorama that it draws along with its buttons.
@Mixin(TitleScreen.class)
abstract class TitleScreenMixin {
	@Unique
	//? if >=26.4
	private static final String PANORAMA = "Lnet/minecraft/client/gui/screens/TitleScreen;extractPanorama(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V";
	//? else
	//private static final String PANORAMA = "Lnet/minecraft/client/gui/screens/TitleScreen;extractPanorama(Lnet/minecraft/client/gui/GuiGraphicsExtractor;F)V";

	@Inject(method = "extractRenderState", at = @At(value = "INVOKE", shift = At.Shift.AFTER, target = PANORAMA))
	private void weatherbound$extractBehind(CallbackInfo info, @Local(argsOnly = true) GuiGraphicsExtractor graphics) {
		Snowfall.extractBehind((Screen) (Object) this, graphics);
	}
}
