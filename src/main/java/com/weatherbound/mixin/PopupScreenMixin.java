package com.weatherbound.mixin;

//? if <26.4 {
/*import com.llamalad7.mixinextras.sugar.Local;
import com.weatherbound.Snowfall;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PopupScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A screen that is open behind a pop-up. Since 26.4 all of them are drawn by one method, see ScreenMixin.
@Mixin(PopupScreen.class)
abstract class PopupScreenMixin {
	@Shadow
	@Final
	private Screen backgroundScreen;

	@Inject(method = "extractBackground", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
			target = "Lnet/minecraft/client/gui/screens/Screen;extractRenderState" + "(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V"))
	private void weatherbound$extractInFrontOfBackgroundScreen(CallbackInfo info, @Local(argsOnly = true) GuiGraphicsExtractor graphics) {
		Snowfall.extractInFront(this.backgroundScreen, graphics);
	}
}
*///?}
