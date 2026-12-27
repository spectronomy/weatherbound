package com.weatherbound;

import com.mojang.blaze3d.platform.InputConstants;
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
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementTabType;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;
import org.jspecify.annotations.Nullable;
//? if >=26.4 {
import net.minecraft.client.gui.components.events.GuiEventListener;
//?} else {
/*import com.mojang.blaze3d.platform.Window;
import net.fabricmc.fabric.api.client.itemgroup.v1.FabricCreativeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
*///?}
//? if >=1.21.9
import net.minecraft.client.input.MouseButtonEvent;
//? if >=1.21.2
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
//? else
//import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;

/** The snow on an open screen: falling behind its windows and lying on top of them. */
public final class Snowfall {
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
		Drawing.push(graphics);
		Drawing.setPose(graphics, new Matrix3x2f());
		attempt(() -> {
			extractFalling(graphics);
			// These do move along, by where the window was in the last frame.
			Drawing.setPose(graphics, WINDOW_POSE);
			scene().extractIcicles(graphics);
		});
		Drawing.pop(graphics);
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
			Drawing.push(graphics);
			Drawing.raise(graphics, 300);
			attempt(() -> {
				SnowScene scene = scene();
				scene.matchPiles(screen.getClass().getName() + screen.getTitle().getString(), windows(screen));
				boolean warm = Weatherbound.config().warmFurnaces && screen instanceof AbstractFurnaceScreen<?> furnace && furnace.getMenu().isLit();
				scene.piles.forEach(pile -> pile.warm = warm);
				followPointer(screen, graphics);

				if (screen instanceof AbstractContainerScreen<?> container) {
					followItems(container.getMenu().getCarried());
				}

				WINDOW_POSE.set(Drawing.pose(graphics));
				scene.extractSettled(graphics);
				finished = true;
			});
			Drawing.pop(graphics);
		}

		// Holding on to a closed screen would keep its whole world in memory.
		snowedOn = null;
		DRAWN_WIDGETS.clear();
	}

	private static void followPointer(Screen screen, GuiGraphicsExtractor graphics) {
		//? if >=26.4 {
		Vector2f mouse = new Vector2f(graphics.mouseX(), graphics.mouseY());
		//?} else {
		/*Minecraft minecraft = Minecraft.getInstance();
		Window window = minecraft.getWindow();
		// Behind a pop-up nothing is under the pointer.
		//~ if >=26.2 'minecraft.screen' -> 'minecraft.gui.screen()'
		Vector2f mouse = minecraft.gui.screen() != screen ? new Vector2f(-1) : new Vector2f(
				(int) (minecraft.mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth()),
				(int) (minecraft.mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight()));
		*///?}
		// The same way back that another mod may have moved the screen, as the drifts moved along with it.
		Vector2f pointer = Drawing.pose(graphics).invert().transformPosition(mouse);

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
	//? if >=1.21.9 {
	static void clicked(Screen screen, MouseButtonEvent event) {
		double x = event.x();
		double y = event.y();
		int button = event.button();
	//?} else
	//static void clicked(Screen screen, double x, double y, int button) {
		if (!finished || !Weatherbound.config().snowballs || button != InputConstants.MOUSE_BUTTON_LEFT || screen.getChildAt(x, y).isPresent()) {
			return;
		}

		// Next to the window, the click would drop the items on the pointer.
		if (screen instanceof AbstractContainerScreen<?> container && (!container.getMenu().getCarried().isEmpty()
				|| new ScreenRectangle(container.leftPos, container.topPos, container.imageWidth, container.imageHeight).containsPoint((int) x, (int) y))) {
			return;
		}

		scene().throwSnowball(new Vector2f((float) x, (float) y), screen.height);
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
			Weatherbound.LOGGER.error("Could not draw snow on the screen, so there will be none until the game restarts", error);
		}
	}

	private static boolean isWanted(Screen screen) {
		if (screen instanceof PauseScreen pause && !pause.showsPauseMenu()) {
			return false;
		}

		// The preview shows the settings as they are being changed, and snow by the old ones next to it would confuse.
		if (Weatherbound.HAS_SETTINGS_SCREEN && SettingsScreen.isOpenOn(screen)) {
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
			//? if >=26.4 {
			for (GuiEventListener tab : creative.tabBarTop.children()) {
				ScreenRectangle area = tab.getRectangle();
				int sunk = tab == creative.tabBarTop.currentTabButton() ? 0 : 2;
				windows.add(withoutCorners(area.left(), area.top() + sunk, area.width(), area.height()));
			}
			//?} else {
			/*FabricCreativeInventoryScreen pages = (FabricCreativeInventoryScreen) creative;

			for (CreativeModeTab tab : pages.getItemGroupsOnPage(pages.getCurrentPage())) {
				if (tab.row() == CreativeModeTab.Row.TOP) {
					int sunk = tab == CreativeModeInventoryScreen.selectedTab ? 0 : 2;
					windows.add(withoutCorners(creative.leftPos + creative.getTabX(tab), creative.topPos - 28 + sunk, 26, 32));
				}
			}
			*///?}
		} else if (screen instanceof AbstractContainerScreen<?> container) {
			windows.add(withoutCorners(container.leftPos, container.topPos, container.imageWidth, container.imageHeight));

			//? if >=1.21.2 {
			var recipeBook = screen instanceof AbstractRecipeBookScreen<?> recipes ? recipes.recipeBookComponent : null;
			//?} else
			//var recipeBook = screen instanceof RecipeUpdateListener recipes ? recipes.getRecipeBookComponent() : null;

			if (recipeBook != null && recipeBook.isVisible()) {
				int left = (screen.width - 147) / 2 - (recipeBook.widthTooNarrow ? 0 : 86);
				windows.add(withoutCorners(left, (screen.height - 166) / 2, 147, 166));
			}
		} else {
			if (screen instanceof AdvancementsScreen advancements && config.windowPiles) {
				addAdvancements(advancements, windows);
			}

			for (AbstractWidget widget : Screens.getWidgets(screen)) {
				// Anything lower is a checkbox, a page arrow or plain text, without an edge for snow to lie on.
				if (config.buttonPiles && DRAWN_WIDGETS.contains(widget) && widget.alpha > 0.5F && widget.getHeight() >= Button.DEFAULT_HEIGHT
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
		//? if >=26.2 {
		int windowLeft = screen.leftPos;
		int windowTop = screen.topPos;
		//?} else {
		/*int windowLeft = (screen.width - AdvancementsScreen.WINDOW_WIDTH) / 2;
		int windowTop = (screen.height - AdvancementsScreen.WINDOW_HEIGHT) / 2;
		*///?}
		int left = windowLeft;

		// The game does not draw a lone tab.
		if (screen.tabs.size() > 1) {
			for (AdvancementTab tab : screen.tabs.values()) {
				AdvancementTabType type = tab.getType();

				if (type == AdvancementTabType.ABOVE) {
					int sunk = tab == screen.selectedTab ? 0 : 4;
					left = windowLeft + type.getX(tab.getIndex());
					windows.add(withoutCorners(left, windowTop + type.getY(tab.getIndex()) + sunk, type.width, type.height));
					left += type.width;
				}
			}
		}

		// The part of the window's own edge that no tab stands on.
		windows.add(withoutCorners(left, windowTop, windowLeft + AdvancementsScreen.WINDOW_WIDTH - left, AdvancementsScreen.WINDOW_HEIGHT));
	}

	private static ScreenRectangle withoutCorners(int left, int top, int width, int height) {
		return new ScreenRectangle(left + 2, top, width - 4, height);
	}
}
