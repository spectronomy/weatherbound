package com.weatherbound;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementTabType;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The snow on an open screen: falling behind its windows and lying on top of them. */
public final class Snowfall {
	private static final Logger LOGGER = LoggerFactory.getLogger("weatherbound");
	private static final long CLOSED_AFTER_MILLIS = 500;
	private static @Nullable SnowScene scene;
	private static final Set<AbstractWidget> DRAWN_WIDGETS = Collections.newSetFromMap(new IdentityHashMap<>());
	private static boolean broken;
	private static boolean snowed;
	private static boolean askedForBackground;
	private static @Nullable Screen snowedOn;
	/** Whether the snow on the last screen that was drawn is complete. */
	static boolean finished;
	private static long lastFrame;
	private static @Nullable Vector2f lastPointer;
	private static final Matrix3x2f WINDOW_POSE = new Matrix3x2f();
	private static ItemStack lastCarried = ItemStack.EMPTY;
	/** Items that went straight to another slot since the last frame. */
	private static int quickMoved;

	private Snowfall() {
	}

	/** Runs before a screen and everything in it. */
	public static void beginFrame() {
		snowed = false;
		askedForBackground = false;
		finished = false;
	}

	/** Notes that the screen drew its own background, or chose to have none. */
	public static void askForBackground() {
		askedForBackground = true;
	}

	/** Other mods can put a picture in place of a screen's background, and then no part of the screen's own is drawn. */
	public static void extractOverReplacedBackground(Screen screen, GuiGraphicsExtractor graphics) {
		if (!askedForBackground) {
			extractBehind(screen, graphics);
		}
	}

	/** Mods hide buttons in ways of their own. What they all have in common is that the button does not get drawn. */
	public static void drawn(AbstractWidget widget) {
		if (snowedOn != null) {
			DRAWN_WIDGETS.add(widget);
		}
	}

	/** Runs over the darkened world and before the windows, so that slots and text stay readable. */
	public static void extractBehind(Screen screen, GuiGraphicsExtractor graphics) {
		if (Weatherbound.snowfall() == 0 || broken || snowed || !isWanted(screen)) {
			return;
		}

		snowed = true;
		snowedOn = screen;
		// Other mods move and scale whole screens as they open. The weather stays where it is.
		graphics.pose().pushMatrix().identity();
		attempt(() -> {
			extractFalling(graphics);
			// These do move along, by where the window was in the last frame.
			graphics.pose().set(WINDOW_POSE);
			scene().extractIcicles(graphics);
		});
		graphics.pose().popMatrix();
	}

	private static void extractFalling(GuiGraphicsExtractor graphics) {
		SnowScene scene = scene();
		scene.config = Weatherbound.config();
		scene.snowfall = Weatherbound.snowfall();
		scene.cover = Weatherbound.cover();
		scene.storm = Weatherbound.storm();
		scene.frost = Weatherbound.frost();
		long now = Util.getMillis();
		long passed = now - lastFrame;
		lastFrame = now;

		if (passed > CLOSED_AFTER_MILLIS) {
			startOver();
			passed = 0;
		}

		scene.snowed = Weatherbound.snowed();
		scene.advance(passed / 1000.0F);
		scene.extractFalling(graphics, new ScreenRectangle(0, 0, graphics.guiWidth(), graphics.guiHeight()));
	}

	static SnowScene scene() {
		if (scene == null) {
			scene = new SnowScene("thinned_snow", Weatherbound.config(), true);
		}

		return scene;
	}

	/** Runs once the windows are drawn, for the snow that lies on them. It moves along if another mod moves the screen. */
	public static void extractInFront(Screen screen, GuiGraphicsExtractor graphics) {
		if (snowedOn == screen) {
			attempt(() -> {
				SnowScene scene = scene();
				scene.matchPiles(screen.getClass().getName() + screen.getTitle().getString(), windows(screen));
				boolean warm = Weatherbound.config().warmFurnaces && screen instanceof AbstractFurnaceScreen<?> furnace && furnace.getMenu().isLit();
				scene.piles.forEach(pile -> pile.warm = warm);
				followPointer(graphics);

				if (screen instanceof AbstractContainerScreen<?> container) {
					followItems(container.getMenu().getCarried());
				}

				WINDOW_POSE.set(graphics.pose());
				scene.extractSettled(graphics);
				finished = true;
			});
		}

		// Holding on to a closed screen would keep its whole world in memory.
		snowedOn = null;
		DRAWN_WIDGETS.clear();
	}

	private static void followPointer(GuiGraphicsExtractor graphics) {
		// The same way back that another mod may have moved the screen, as the drifts moved along with it.
		Vector2f pointer = new Matrix3x2f(graphics.pose()).invert().transformPosition(new Vector2f(graphics.mouseX(), graphics.mouseY()));

		if (Weatherbound.config().mouse && lastPointer != null && !lastPointer.equals(pointer)) {
			scene().brush(lastPointer, pointer);
		}

		lastPointer = pointer;
		scene().pointer = Weatherbound.config().mouse ? pointer : null;
	}

	private static void followItems(ItemStack carried) {
		int moved = quickMoved;
		quickMoved = 0;

		if (!ItemStack.isSameItemSameComponents(carried, lastCarried)) {
			moved += Math.max(carried.getCount(), lastCarried.getCount());
		} else {
			moved += Math.abs(carried.getCount() - lastCarried.getCount());
		}

		if (moved > 0) {
			lastCarried = carried.copy();

			if (Weatherbound.config().itemMoves) {
				scene().jolt(lastPointer, moved);
			}
		}
	}

	/** Runs when items are sent straight to another slot, without ever being on the pointer. */
	public static void quickMoved(ItemStack items) {
		quickMoved += items.getCount();
	}

	/** Runs before a click does anything. One on an empty part of the screen throws a snowball there. */
	static void clicked(Screen screen, MouseButtonEvent event) {
		if (!finished || !Weatherbound.config().snowballs || !event.isLeftMouse() || screen.getChildAt(event.x(), event.y()).isPresent()) {
			return;
		}

		// Next to the window, the click would drop the items on the pointer.
		if (screen instanceof AbstractContainerScreen<?> container && (!container.getMenu().getCarried().isEmpty()
				|| new ScreenRectangle(container.leftPos, container.topPos, container.imageWidth, container.imageHeight).containsPoint((int) event.x(), (int) event.y()))) {
			return;
		}

		scene().throwSnowball(new Vector2f((float) event.x(), (float) event.y()), screen.height);
	}

	/** Runs when a button is pressed, before it does anything. */
	public static void pressed(AbstractWidget widget) {
		if (finished && Weatherbound.config().mouse) {
			scene().shakeOff(widget.getRectangle());
		}
	}

	/** Snow is not worth a crash: if another mod or a new version of the game gets in its way, it stops. */
	static void attempt(Runnable drawing) {
		if (broken) {
			return;
		}

		try {
			drawing.run();
		} catch (RuntimeException | LinkageError error) {
			broken = true;
			LOGGER.error("Could not draw snow on the screen, so there will be none until the game restarts", error);
		}
	}

	private static boolean isWanted(Screen screen) {
		if (screen instanceof PauseScreen pause && !pause.showsPauseMenu()) {
			return false;
		}

		// The preview shows the settings as they are being changed, and snow by the old ones next to it would confuse.
		if (SettingsScreen.isOpenOn(screen)) {
			return false;
		}

		SnowConfig config = Weatherbound.config();
		String name = screen.getClass().getName();
		String lowerCaseName = name.toLowerCase(Locale.ROOT);

		if (config.hiddenOn.stream().anyMatch(part -> !part.isBlank() && lowerCaseName.contains(part.strip().toLowerCase(Locale.ROOT)))) {
			return false;
		} else if (Minecraft.getInstance().level == null) {
			return true;
		} else if (!name.startsWith("net.minecraft.") && !name.startsWith("com.mojang.")) {
			return config.otherMods;
		} else {
			return screen instanceof AbstractContainerScreen ? config.inventories : config.gameMenus;
		}
	}

	/** Lets the drifts take shape again after a change of settings. */
	static void startOver() {
		scene().close();
		lastPointer = null;
		lastCarried = ItemStack.EMPTY;
		quickMoved = 0;
	}

	private static List<ScreenRectangle> windows(Screen screen) {
		SnowConfig config = Weatherbound.config();
		List<ScreenRectangle> windows = new ArrayList<>();

		if (screen instanceof AbstractContainerScreen && !config.windowPiles) {
			return windows;
		}

		if (screen instanceof CreativeModeInventoryScreen creative) {
			// The tabs take up the whole top edge of the window itself.
			for (GuiEventListener tab : creative.tabBarTop.children()) {
				ScreenRectangle area = tab.getRectangle();
				int sunk = tab == creative.tabBarTop.currentTabButton() ? 0 : 2;
				windows.add(withoutCorners(area.left(), area.top() + sunk, area.width(), area.height()));
			}
		} else if (screen instanceof AbstractContainerScreen<?> container) {
			windows.add(withoutCorners(container.leftPos, container.topPos, container.imageWidth, container.imageHeight));

			if (screen instanceof AbstractRecipeBookScreen<?> recipes && recipes.recipeBookComponent.isVisible()) {
				int left = (screen.width - 147) / 2 - (recipes.recipeBookComponent.isWidthTooNarrow() ? 0 : 86);
				windows.add(withoutCorners(left, (screen.height - 166) / 2, 147, 166));
			}
		} else {
			if (screen instanceof AdvancementsScreen advancements && config.windowPiles) {
				addAdvancements(advancements, windows);
			}

			for (AbstractWidget widget : Screens.getWidgets(screen)) {
				// Anything lower is a checkbox, a page arrow or plain text, without an edge for snow to lie on.
				if (config.buttonPiles && DRAWN_WIDGETS.contains(widget) && widget.getAlpha() > 0.5F && widget.getHeight() >= Button.DEFAULT_HEIGHT
						&& (widget instanceof AbstractButton || widget instanceof AbstractSliderButton)) {
					windows.add(widget.getRectangle());
				}
			}
		}

		// Other mods may have empty widgets, and there is no room for a drift on anything this narrow.
		windows.removeIf(window -> window.width() < 8);
		return windows;
	}

	private static void addAdvancements(AdvancementsScreen screen, List<ScreenRectangle> windows) {
		int left = screen.leftPos;

		// The game does not draw a lone tab.
		if (screen.tabs.size() > 1) {
			for (AdvancementTab tab : screen.tabs.values()) {
				AdvancementTabType type = tab.getType();

				if (type == AdvancementTabType.ABOVE) {
					int sunk = tab == screen.selectedTab ? 0 : 4;
					left = screen.leftPos + type.getX(tab.getIndex());
					windows.add(withoutCorners(left, screen.topPos + type.getY(tab.getIndex()) + sunk, type.getWidth(), type.getHeight()));
					left += type.getWidth();
				}
			}
		}

		// The part of the window's own edge that no tab stands on.
		windows.add(withoutCorners(left, screen.topPos, screen.leftPos + AdvancementsScreen.WINDOW_WIDTH - left, AdvancementsScreen.WINDOW_HEIGHT));
	}

	private static ScreenRectangle withoutCorners(int left, int top, int width, int height) {
		return new ScreenRectangle(left + 2, top, width - 4, height);
	}
}
