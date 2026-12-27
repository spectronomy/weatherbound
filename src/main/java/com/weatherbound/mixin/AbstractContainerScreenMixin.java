package com.weatherbound.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.weatherbound.Snowfall;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ContainerInput;
//? if >=26.4
import net.minecraft.client.gui.components.inventory.SlotWidget;
//? else
//import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Ahead of ScreenMixin, so that an item carried on the cursor passes in front of the snow.
@Mixin(AbstractContainerScreen.class)
abstract class AbstractContainerScreenMixin {
	//? if >=1.21.6 {
	@Inject(method = "extractCarriedItem", at = @At("HEAD"))
	//?} else {
	/*// Every container calls this last of all, when its recipe book is there too.
	@Inject(method = "renderTooltip", at = @At("HEAD"))
	*///?}
	private void weatherbound$extractInFront(CallbackInfo info, @Local(argsOnly = true) GuiGraphicsExtractor graphics) {
		Snowfall.extractInFront((Screen) (Object) this, graphics);
	}

	// shortcut: the creative inventory replaces this method, so its quick moves shake nothing. Hook that one too if anyone misses it.
	//? if >=26.4 {
	@Inject(method = "slotClicked", at = @At("HEAD"))
	private void weatherbound$quickMoved(SlotWidget slot, int slotId, int button, ContainerInput input, CallbackInfo info) {
	//?} else {
	/*@Inject(method = "slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V", at = @At("HEAD"))
	private void weatherbound$quickMoved(Slot slot, int slotId, int button, ContainerInput input, CallbackInfo info) {
	*///?}
		if (input == ContainerInput.QUICK_MOVE && slot != null) {
			//~ if >=26.4 'slot.getItem()' -> 'slot.slot().getItem()'
			Snowfall.quickMoved(slot.slot().getItem());
		}
	}
}
