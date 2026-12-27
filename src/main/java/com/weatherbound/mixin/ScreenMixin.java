package com.weatherbound.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.weatherbound.Snowfall;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Ahead of other mods, so that their wraps around the background go around this one and can leave it out.
@Mixin(value = Screen.class, priority = 900)
abstract class ScreenMixin {
	@Unique
	private static final String FRAME = "extractRenderStateWithTooltipAndSubtitles";

	@Inject(method = FRAME, at = @At("HEAD"))
	private void weatherbound$beginFrame(GuiGraphicsExtractor graphics, CallbackInfo info) {
		Snowfall.beginFrame();
	}

	@WrapOperation(method = FRAME, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
	private void weatherbound$askForBackground(Screen screen, GuiGraphicsExtractor graphics, Operation<Void> original) {
		Snowfall.askForBackground();
		original.call(screen, graphics);
	}

	@Inject(method = FRAME, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
	private void weatherbound$extractOverReplacedBackground(GuiGraphicsExtractor graphics, CallbackInfo info) {
		Snowfall.extractOverReplacedBackground((Screen) (Object) this, graphics);
	}

	// Screens of other mods often draw these on their own, without the method that usually does it.
	@Inject(method = {"extractMenuBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", "extractTransparentBackground"}, at = @At("TAIL"))
	private void weatherbound$extractBehind(GuiGraphicsExtractor graphics, CallbackInfo info) {
		Snowfall.extractBehind((Screen) (Object) this, graphics);
	}

	@Inject(method = FRAME, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;extractDeferredElements()V"))
	private void weatherbound$extractInFront(GuiGraphicsExtractor graphics, CallbackInfo info) {
		Snowfall.extractInFront((Screen) (Object) this, graphics);
	}

	// A screen that is open behind a pop-up.
	@Inject(method = "extractBackgroundScreen", at = @At("TAIL"))
	private static void weatherbound$extractInFrontOfBackgroundScreen(GuiGraphicsExtractor graphics, Screen screen, CallbackInfo info) {
		Snowfall.extractInFront(screen, graphics);
	}
}
