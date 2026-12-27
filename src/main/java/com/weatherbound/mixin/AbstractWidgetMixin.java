package com.weatherbound.mixin;

import com.weatherbound.Snowfall;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractWidget.class)
abstract class AbstractWidgetMixin {
	@Unique
	//? if >=26.4
	private static final String ARGS = "(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V";
	//? else
	//private static final String ARGS = "(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V";

	@Unique
	//? if >=1.21.9
	private static final String CLICK = "(Lnet/minecraft/client/input/MouseButtonEvent;Z)V";
	//? else
	//private static final String CLICK = "(DD)V";

	@Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/AbstractWidget;extractWidgetRenderState" + ARGS))
	private void weatherbound$drawn(CallbackInfo info) {
		Snowfall.drawn((AbstractWidget) (Object) this);
	}

	@Inject(method = "mouseClicked", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/AbstractWidget;onClick" + CLICK))
	private void weatherbound$pressed(CallbackInfoReturnable<Boolean> info) {
		Snowfall.pressed((AbstractWidget) (Object) this);
	}
}
