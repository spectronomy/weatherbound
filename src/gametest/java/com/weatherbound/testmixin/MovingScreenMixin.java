package com.weatherbound.testmixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.weatherbound.OtherMods;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Screen.class)
abstract class MovingScreenMixin {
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

	//? if >=26.4 {
	@WrapMethod(method = FRAME)
	private void weatherbound_test$move(GuiGraphicsExtractor graphics, Operation<Void> original) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(0, OtherMods.moveScreen ? 60 : 0);
		original.call(graphics);
		graphics.pose().popMatrix();
	}

	@WrapOperation(method = ALL, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;extractBackground" + "(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
	private void weatherbound_test$replaceBackground(Screen screen, GuiGraphicsExtractor graphics, Operation<Void> original) {
		if (OtherMods.replaceBackground) {
			graphics.fill(0, 0, screen.width, screen.height, 0xFF204060);
		} else {
			original.call(screen, graphics);
		}
	}
	//?} else {
	/*@WrapMethod(method = FRAME)
	private void weatherbound_test$move(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, Operation<Void> original) {
		//? if >=1.21.6 {
		graphics.pose().pushMatrix();
		graphics.pose().translate(0, OtherMods.moveScreen ? 60 : 0);
		//?} else {
		/^graphics.pose().pushPose();
		graphics.pose().translate(0, OtherMods.moveScreen ? 60 : 0, 0);
		^///?}
		original.call(graphics, mouseX, mouseY, partialTick);
		//? if >=1.21.6
		graphics.pose().popMatrix();
		//? else
		//graphics.pose().popPose();
	}

	@WrapOperation(method = ALL, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;extractBackground" + "(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V"))
	private void weatherbound_test$replaceBackground(Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, Operation<Void> original) {
		if (OtherMods.replaceBackground) {
			graphics.fill(0, 0, screen.width, screen.height, 0xFF204060);
		} else {
			original.call(screen, graphics, mouseX, mouseY, partialTick);
		}
	}
	*///?}
}
