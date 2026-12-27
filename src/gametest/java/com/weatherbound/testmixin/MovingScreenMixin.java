package com.weatherbound.testmixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.weatherbound.OtherMods;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Screen.class)
abstract class MovingScreenMixin {
	@WrapMethod(method = "extractRenderStateWithTooltipAndSubtitles")
	private void weatherbound_test$move(GuiGraphicsExtractor graphics, Operation<Void> original) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(0, OtherMods.moveScreen ? 60 : 0);
		original.call(graphics);
		graphics.pose().popMatrix();
	}

	@WrapOperation(method = "extractRenderStateWithTooltipAndSubtitles",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
	private void weatherbound_test$replaceBackground(Screen screen, GuiGraphicsExtractor graphics, Operation<Void> original) {
		if (OtherMods.replaceBackground) {
			graphics.fill(0, 0, screen.width, screen.height, 0xFF204060);
		} else {
			original.call(screen, graphics);
		}
	}
}
