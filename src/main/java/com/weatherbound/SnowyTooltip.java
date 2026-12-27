package com.weatherbound;

import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The snow that settles on the description of an item while the pointer rests on it, unless the item is a hot one. */
public final class SnowyTooltip {
	private static final Set<Item> HOT = Set.of(Items.LAVA_BUCKET, Items.TORCH, Items.SOUL_TORCH, /*? if >=1.21.9 {*/Items.COPPER_TORCH, /*?}*/Items.LANTERN, Items.SOUL_LANTERN, Items.JACK_O_LANTERN,
			Items.CAMPFIRE, Items.SOUL_CAMPFIRE, Items.MAGMA_BLOCK, Items.MAGMA_CREAM, Items.FIRE_CHARGE, Items.BLAZE_ROD, Items.BLAZE_POWDER, Items.FLINT_AND_STEEL);
	private static final long GONE_AFTER_MILLIS = 300;
	private static final float SECONDS_BARE = 0.7F;
	private static final float SECONDS_TO_SETTLE = 6;
	/** How much lies on a hot one at first, to have something to melt. */
	static final float COVER_TO_MELT = 0.7F;

	static final SnowScene SCENE = new SnowScene("tooltip_snow", new SnowConfig(), false);
	private static ItemStack lastItem = ItemStack.EMPTY;
	private static long lastFrame;
	private static float age;

	private SnowyTooltip() {
	}

	/** Runs right after the panel of a tooltip, and before its text. */
	public static void extract(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
		//~ if >=26.2 'getInstance().screen' -> 'getInstance().gui.screen()'
		if (Snowfall.finished && Weatherbound.config().tooltips && Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> screen) {
			//? if >=26.4
			ItemStack item = screen.getHoveredSlot() == null ? ItemStack.EMPTY : screen.getHoveredSlot().slot().getItem();
			//? else
			//ItemStack item = screen.hoveredSlot == null ? ItemStack.EMPTY : screen.hoveredSlot.getItem();

			if (!item.isEmpty()) {
				Drawing.push(graphics);
				Drawing.raise(graphics, 400);
				Snowfall.attempt(() -> extract(graphics, item, area(x, y, width, height)));
				Drawing.pop(graphics);
			}
		}
	}

	/** The panel around the text, never tall enough to pass for a window with room for high drifts. */
	static ScreenRectangle area(int x, int y, int width, int height) {
		return new ScreenRectangle(x - 3, y - 4, width + 6, Math.min(height + 8, 20));
	}

	private static void extract(GuiGraphicsExtractor graphics, ItemStack item, ScreenRectangle area) {
		long now = Util.getMillis();
		long passed = now - lastFrame;
		lastFrame = now;

		if (passed > GONE_AFTER_MILLIS || !item.is(lastItem.getItem())) {
			lastItem = item.copy();
			SCENE.clear();
			age = 0;
			passed = 0;
		}

		age += passed / 1000.0F;
		boolean hot = HOT.contains(item.getItem());
		SCENE.config = Weatherbound.config();
		SCENE.snowfall = Weatherbound.snowfall();
		SCENE.cover = hot ? COVER_TO_MELT : 0;
		SCENE.matchPiles(List.of(area));
		SnowPile pile = SCENE.piles.getFirst();
		pile.warm = hot;

		if (hot) {
			SCENE.advance(passed / 1000.0F);
		} else {
			pile.settle((age - SECONDS_BARE) / SECONDS_TO_SETTLE);
		}

		SCENE.extractSettled(graphics);
	}
}
