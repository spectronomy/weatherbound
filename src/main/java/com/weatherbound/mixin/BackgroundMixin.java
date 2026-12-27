package com.weatherbound.mixin;

import com.weatherbound.Snowfall;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Windows draw their own panel after calling super, so the end of the base method is over the darkened world and still
// behind the window. The other two classes never call super.
@Mixin({Screen.class, PauseScreen.class, DeathScreen.class})
abstract class BackgroundMixin {
	@Inject(method = "extractBackground", at = @At("TAIL"))
	private void weatherbound$extractBehind(GuiGraphicsExtractor graphics, CallbackInfo info) {
		Snowfall.extractBehind((Screen) (Object) this, graphics);
	}
}
