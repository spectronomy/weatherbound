package com.weatherbound.mixin;

import com.weatherbound.Snowfall;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ContainerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Ahead of ScreenMixin, so that an item carried on the cursor passes in front of the snow.
@Mixin(AbstractContainerScreen.class)
abstract class AbstractContainerScreenMixin {
	@Inject(method = "extractCarriedItem", at = @At("HEAD"))
	private void weatherbound$extractInFront(GuiGraphicsExtractor graphics, CallbackInfo info) {
		Snowfall.extractInFront((Screen) (Object) this, graphics);
	}

	// shortcut: the creative inventory replaces this method, so its quick moves shake nothing. Hook that one too if anyone misses it.
	@Inject(method = "slotClicked", at = @At("HEAD"))
	private void weatherbound$quickMoved(SlotWidget slot, int slotId, int button, ContainerInput input, CallbackInfo info) {
		if (input == ContainerInput.QUICK_MOVE && slot != null) {
			Snowfall.quickMoved(slot.slot().getItem());
		}
	}
}
