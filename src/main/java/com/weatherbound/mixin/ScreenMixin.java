package com.weatherbound.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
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
	//? if >=1.21.9
	private static final String FRAME = "extractRenderStateWithTooltipAndSubtitles";
	//? else
	//private static final String FRAME = "renderWithTooltip";

	/** The method that has the background drawn. */
	@Unique
	//? if >=1.21.6 {
	private static final String ALL = FRAME;
	//?} else
	//private static final String ALL = "render";

	@Unique
	//? if >=26.4
	private static final String ARGS = "(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V";
	//? else
	//private static final String ARGS = "(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V";

	@Unique
	private static final String BACKGROUND = "Lnet/minecraft/client/gui/screens/Screen;extractBackground" + ARGS;
	@Unique
	private static final String CONTENTS = "Lnet/minecraft/client/gui/screens/Screen;extractRenderState" + ARGS;

	@Inject(method = FRAME, at = @At("HEAD"))
	private void weatherbound$beginFrame(CallbackInfo info) {
		Snowfall.beginFrame();
	}

	@WrapOperation(method = ALL, at = @At(value = "INVOKE", target = BACKGROUND))
	//? if >=26.4 {
	private void weatherbound$askForBackground(Screen screen, GuiGraphicsExtractor graphics, Operation<Void> original) {
		Snowfall.askForBackground();
		original.call(screen, graphics);
	}
	//?} else {
	/*private void weatherbound$askForBackground(Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, Operation<Void> original) {
		Snowfall.askForBackground();
		original.call(screen, graphics, mouseX, mouseY, partialTick);
	}
	*///?}

	@Inject(method = ALL, at = @At(value = "INVOKE", target = BACKGROUND, shift = At.Shift.AFTER))
	private void weatherbound$extractOverReplacedBackground(CallbackInfo info, @Local(argsOnly = true) GuiGraphicsExtractor graphics) {
		Snowfall.extractOverReplacedBackground((Screen) (Object) this, graphics);
	}

	// Screens of other mods often draw these on their own, without the method that usually does it.
	@Inject(method = {"extractMenuBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", "extractTransparentBackground"}, at = @At("TAIL"))
	private void weatherbound$extractBehind(CallbackInfo info, @Local(argsOnly = true) GuiGraphicsExtractor graphics) {
		Snowfall.extractBehind((Screen) (Object) this, graphics);
	}

	@Inject(method = FRAME, at = @At(value = "INVOKE", target = CONTENTS, shift = At.Shift.AFTER))
	private void weatherbound$extractInFront(CallbackInfo info, @Local(argsOnly = true) GuiGraphicsExtractor graphics) {
		Snowfall.extractInFront((Screen) (Object) this, graphics);
	}

	//? if >=26.4 {
	// A screen that is open behind a pop-up.
	@Inject(method = "extractBackgroundScreen", at = @At("TAIL"))
	private static void weatherbound$extractInFrontOfBackgroundScreen(GuiGraphicsExtractor graphics, Screen screen, CallbackInfo info) {
		Snowfall.extractInFront(screen, graphics);
	}
	//?}
}
