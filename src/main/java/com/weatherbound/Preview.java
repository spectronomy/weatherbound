package com.weatherbound;

import dev.isxander.yacl3.gui.image.ImageRenderer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import org.joml.Vector2f;

/** Shows beside the settings what the one under the pointer does, with real snow that follows the settings before they are saved. */
final class Preview {
	private static final String TEXT = SettingsScreen.TEXT + "preview.";
	private static final Identifier DIAMOND = Identifier.withDefaultNamespace("textures/item/diamond.png");
	private static final Identifier SLOT = Identifier.withDefaultNamespace("container/slot");
	private static final Identifier FLAME = Identifier.withDefaultNamespace("container/furnace/lit_progress");
	private static final Identifier ARROW = Identifier.withDefaultNamespace("container/furnace/burn_progress");
	private static final int EDGE = 0xFF0B1118;
	private static final int SNOW = 0xFFFFFFFF;
	private static final int SHADE = 0xFFD7EFEF;
	private static final int BACKGROUND = 0xFF2B2F38;
	private static final int GROWS_FASTER = 10;
	private static final int WINDOW_HEIGHT = 43;
	private static final int BUTTON_HEIGHT = 20;
	private static final int SLOTS_TOP = 19;

	private static final float SECONDS_PER_MOVE = 3.4F;
	private static final float PICKED_UP = 1;
	private static final float PUT_DOWN = 2.4F;

	/** One row of pixels each: 1 is the outline and 2 the inside of the arrow. */
	private static final String[] POINTER = {"1", "11", "121", "1221", "12221", "122221", "1222221", "12222221", "122221111", "1221221", "121 1221", "11  1221", "     11"};

	private enum Place {
		OUTDOORS, INDOORS, CLEAR
	}

	private final SettingsScreen settings;
	final SnowConfig draft = new SnowConfig();
	final List<SnowScene> scenes = List.of(this.scene(0), this.scene(1), this.scene(2));
	private String topic = "";
	private float time;
	private long lastFrame = Util.getMillis();
	private int pileHeight;
	private Vector2f pointer = new Vector2f();

	Preview(SettingsScreen settings) {
		this.settings = settings;
	}

	/** The library takes its height into account for the text below it. */
	ImageRenderer of(String topic) {
		return new ImageRenderer() {
			@Override
			public int render(GuiGraphicsExtractor graphics, int x, int y, int width, float partialTicks) {
				int height = Math.clamp(graphics.guiHeight() * 2L / 5, 90, 150);
				Preview.this.show(topic);
				Preview.this.extract(graphics, new ScreenRectangle(x, y, width, height));
				return height;
			}

			@Override
			public void close() {
			}
		};
	}

	private SnowScene scene(int number) {
		return new SnowScene("preview_snow_" + number, this.draft, false);
	}

	private void show(String topic) {
		if (!this.topic.equals(topic)) {
			this.topic = topic;
			this.startOver();
		}
	}

	private void startOver() {
		this.time = 0;
		this.scenes.forEach(SnowScene::clear);
	}

	private void extract(GuiGraphicsExtractor graphics, ScreenRectangle frame) {
		this.settings.read(this.topic, this.draft);
		long now = Util.getMillis();
		float seconds = Math.min(now - this.lastFrame, 100) / 1000.0F;
		this.lastFrame = now;
		this.time += seconds;

		if (this.pileHeight != this.draft.pileHeight) {
			this.pileHeight = this.draft.pileHeight;
			this.startOver();
		}

		extractRounded(graphics, frame.left(), frame.top(), frame.width(), frame.height(), EDGE);
		ScreenRectangle area = new ScreenRectangle(frame.left() + 1, frame.top() + 1, frame.width() - 2, frame.height() - 2);

		if (this.topic.equals("when")) {
			this.extractPlaces(graphics, area, seconds);
		} else {
			this.extractMenu(graphics, area, seconds);
		}
	}

	/** A button in each of three places, to tell apart when it snows. */
	private void extractPlaces(GuiGraphicsExtractor graphics, ScreenRectangle area, float seconds) {
		int height = area.height() / 3;

		for (Place place : Place.values()) {
			ScreenRectangle part = new ScreenRectangle(area.left(), area.top() + place.ordinal() * height, area.width(), height - 1);
			ScreenRectangle button = new ScreenRectangle(part.left() + 12, part.bottom() - 17, part.width() - 24, 14);
			boolean snows = switch (this.draft.when) {
				case ON_ME -> place == Place.OUTDOORS;
				case SNOWY_WEATHER -> place != Place.CLEAR;
				case ALWAYS -> true;
				case NEVER -> false;
			};
			SnowScene scene = this.scenes.get(place.ordinal());
			scene.cover = 1;
			scene.haste = 1;
			scene.storm = 0;
			this.extractScene(graphics, scene, part, snows, List.of(button), seconds,
					() -> extractButton(graphics, button, TEXT + "place." + place.name().toLowerCase(Locale.ROOT), false));
		}
	}

	private void extractMenu(GuiGraphicsExtractor graphics, ScreenRectangle area, float seconds) {
		SnowScene scene = this.scenes.getFirst();
		int width = Math.min(area.width() - 20, 160);
		int left = area.left() + (area.width() - width) / 2;
		int spare = area.height() - WINDOW_HEIGHT - BUTTON_HEIGHT;
		int headroom = Math.clamp(spare * 3 / 4, 0, 50);
		int gap = Math.clamp(spare - headroom, 4, 13);
		int top = area.top() + headroom;
		ScreenRectangle window = new ScreenRectangle(left, top, width, WINDOW_HEIGHT);
		List<ScreenRectangle> buttons = new ArrayList<>();
		List<String> labels = switch (this.topic) {
			case "gameMenus" -> List.of("menu.returnToGame", "gui.advancements", "menu.options");
			case "mainMenu" -> List.of("menu.singleplayer", "menu.multiplayer", "menu.options");
			case "inventories", "warmFurnaces", "hiddenOn", "itemMoves", "tooltips", "icicles", "snowman", "memory", "fox" -> List.of();
			default -> List.of("menu.options");
		};
		boolean hasWindow = labels.size() < 3 && !this.topic.equals("tooltips") && !this.isClosed();

		for (int button = 0; button < labels.size(); button++) {
			buttons.add(new ScreenRectangle(left, hasWindow ? window.bottom() + gap : top + button * (BUTTON_HEIGHT + Math.min(gap, 6)), width, BUTTON_HEIGHT));
		}

		boolean snows = switch (this.topic) {
			case "inventories" -> this.draft.inventories;
			case "gameMenus" -> this.draft.gameMenus;
			case "otherMods" -> this.draft.otherMods;
			case "mainMenu" -> this.draft.mainMenu && this.draft.when == SnowConfig.When.ALWAYS;
			case "hiddenOn" -> false;
			default -> true;
		};

		List<ScreenRectangle> ledges = new ArrayList<>();

		if (hasWindow && this.draft.windowPiles) {
			ledges.add(new ScreenRectangle(window.left() + 2, window.top(), window.width() - 4, window.height()));
		}

		if (this.draft.buttonPiles) {
			ledges.addAll(buttons);
		}

		List<Component> names = List.of(Component.translatable("item.minecraft.diamond"), Component.translatable("item.minecraft.lava_bucket"));

		if (this.topic.equals("tooltips") && this.draft.tooltips) {
			for (int name = 0; name < names.size(); name++) {
				ledges.add(SnowyTooltip.area(left + 10, tooltipTop(top, name), Minecraft.getInstance().font.width(names.get(name)), 8));
			}
		}

		this.act(scene, area, window, buttons, seconds);
		this.extractScene(graphics, scene, area, snows, ledges, seconds, () -> {
			if (hasWindow) {
				this.extractWindow(graphics, window);
			}

			for (int button = 0; button < buttons.size(); button++) {
				boolean hovered = this.topic.equals("mouse") && buttons.get(button).containsPoint((int) this.pointer.x, (int) this.pointer.y);
				extractButton(graphics, buttons.get(button), labels.get(button), hovered);
			}

			if (this.topic.equals("tooltips")) {
				for (int name = 0; name < names.size(); name++) {
					int y = tooltipTop(top, name);
					//? if >=1.21.6
					TooltipRenderUtil.extractTooltipBackground(graphics, left + 10, y, Minecraft.getInstance().font.width(names.get(name)), 8, null);
					//? elif >=1.21.2
					//TooltipRenderUtil.renderTooltipBackground(graphics, left + 10, y, Minecraft.getInstance().font.width(names.get(name)), 8, 0, null);
					//? else
					//TooltipRenderUtil.renderTooltipBackground(graphics, left + 10, y, Minecraft.getInstance().font.width(names.get(name)), 8, 0);
					graphics.text(Minecraft.getInstance().font, names.get(name), left + 10, y, SNOW);
				}
			}
		});

		if (this.topic.equals("itemMoves")) {
			this.extractMovingItems(graphics, window);
		}

		if (List.of("mouse", "itemMoves", "icicles", "snowman", "memory", "fox").contains(this.topic)) {
			extractPointer(graphics, (int) this.pointer.x, (int) this.pointer.y);
		}
	}

	private static int tooltipTop(int top, int number) {
		return top + 8 + number * 30;
	}

	private static int slotLeft(ScreenRectangle window, int slot) {
		return window.left() + (window.width() - slotCount(window) * 18) / 2 + slot * 18;
	}

	private static int slotCount(ScreenRectangle window) {
		return (window.width() - 14) / 18;
	}

	private static Vector2f slotMiddle(ScreenRectangle window, int slot) {
		return new Vector2f(slotLeft(window, slot) + 9, window.top() + SLOTS_TOP + 9);
	}

	/** A whole stack goes from one slot to another and then a single item does, to show the difference. */
	private void extractMovingItems(GuiGraphicsExtractor graphics, ScreenRectangle window) {
		float part = this.time % SECONDS_PER_MOVE;
		boolean carried = part >= PICKED_UP && part < PUT_DOWN;
		Vector2f place = carried ? this.pointer : slotMiddle(window, part < PICKED_UP ? 1 : slotCount(window) - 2);
		int x = Math.round(place.x) - 8;
		int y = Math.round(place.y) - 8;
		String count = Integer.toString(this.time < SECONDS_PER_MOVE ? 64 : 1);
		Drawing.picture(graphics, DIAMOND, x, y, 16, 16);
		graphics.text(Minecraft.getInstance().font, count, x + 17 - Minecraft.getInstance().font.width(count), y + 9, SNOW);
	}

	/** Plays the part that needs more than falling snow, over and over. */
	private void act(SnowScene scene, ScreenRectangle area, ScreenRectangle window, List<ScreenRectangle> buttons, float seconds) {
		float before = this.time - seconds;
		// Snow that was lost comes back in two seconds, whatever the setting.
		float comeBack = this.draft.growSeconds / 2.0F;
		scene.cover = 1;
		scene.haste = 1;
		scene.storm = this.topic.equals("blizzard") ? Mth.approach(scene.storm, this.draft.blizzard ? 1 : 0, seconds * 2) : 0;

		scene.frost = 0;
		scene.snowmanChance = 0;
		scene.foxChance = 0;
		scene.pointer = null;

		switch (this.topic) {
			case "itemMoves" -> {
				scene.haste = comeBack;
				float part = this.time % SECONDS_PER_MOVE;
				Vector2f from = slotMiddle(window, 1);
				Vector2f to = slotMiddle(window, slotCount(window) - 2);
				this.pointer = part < PICKED_UP ? move(to, from, part / PICKED_UP) : move(from, to, (part - PICKED_UP) / (PUT_DOWN - PICKED_UP));

				if (this.draft.itemMoves && (passes(before, PICKED_UP) || passes(before, PUT_DOWN))) {
					scene.jolt(this.pointer, this.time < SECONDS_PER_MOVE ? 64 : 1);
				}

				this.repeatAfter(2 * SECONDS_PER_MOVE);
			}
			case "snowballs" -> {
				scene.haste = comeBack;
				int thrown = (int) (this.time / 1.6F);

				if (this.draft.snowballs && thrown > (int) (before / 1.6F)) {
					float x = window.left() + window.width() * (thrown % 3) / 2.0F;
					scene.throwSnowball(new Vector2f(x, window.top() - 5), area.bottom());
				}
			}
			case "tooltips" -> {
				scene.cover = SnowyTooltip.COVER_TO_MELT;

				if (scene.piles.size() == 2) {
					scene.piles.getFirst().settle(this.time / 4);
					scene.piles.getLast().warm = true;
				}

				this.repeatAfter(8);
			}
			case "icicles" -> {
				scene.frost = Math.min(this.time / 2, 1);
				// They must not grow back while the pointer is still there.
				scene.haste = this.time < 2.8F ? 40 : 1;
				this.sweep(scene, new Vector2f(window.left() - 8, window.bottom() + 3), new Vector2f(window.right() + 4, window.bottom() + 3), this.draft.mouse);
			}
			case "snowman" -> {
				scene.snowmanChance = 1;
				this.sweep(scene, new Vector2f(window.left() - 8, window.top() - 15), new Vector2f(window.right() + 4, window.top() - 15), this.draft.mouse);
			}
			case "memory" -> {
				// It goes over the left half, and then the window closes and opens again.
				Vector2f last = this.pointer;
				Vector2f start = new Vector2f(window.left() - 8, window.top() - 3);
				Vector2f end = new Vector2f(window.left() + window.width() / 2.0F, window.top() - 3);
				Vector2f away = new Vector2f(end.x, window.top() - 25);
				this.pointer = this.time < 1.8F ? move(start, end, this.time - 0.6F) : move(end, away, this.time - 1.8F);

				if (before > 0 && this.time < 1.8F) {
					scene.brush(last, this.pointer);
				}

				if (this.isClosed()) {
					scene.close();
				}

				scene.haste = this.time > 5 ? comeBack : 1;
				this.repeatAfter(7);
			}
			case "fox" -> {
				if (before < 0.4F && this.time >= 0.4F && !scene.piles.isEmpty()) {
					scene.piles.getFirst().sendFox(1);
				}

				// Halfway along, the pointer comes down to it.
				this.pointer = move(new Vector2f(window.right() + 4, window.top() - 45), new Vector2f(window.left() + window.width() * 0.75F, window.top() - 14), this.time - 1.6F);
				scene.pointer = this.draft.mouse ? this.pointer : null;
				this.repeatAfter(6);
			}
			case "growSeconds" -> {
				scene.cover = 0;
				// A new drift gets the snow of its first seconds at once, which would be a lot of it at this speed.
				scene.haste = scene.piles.isEmpty() ? 0 : GROWS_FASTER;
				this.repeatAfter((float) this.draft.growSeconds / GROWS_FASTER + 3);
			}
			case "warmFurnaces" -> {
				scene.piles.forEach(pile -> pile.warm = this.draft.warmFurnaces);
				this.repeatAfter(11);
			}
			case "slides", "volume" -> {
				scene.haste = comeBack;

				if (this.draft.slides && (int) (this.time / 2.5F) > (int) (before / 2.5F)) {
					scene.piles.forEach(SnowPile::slip);
				}
			}
			case "mouse" -> {
				Vector2f last = this.pointer;
				Vector2f start = new Vector2f(window.left() - 8, window.top() - 3);
				Vector2f end = new Vector2f(window.right() + 4, window.top() - 3);
				ScreenRectangle button = buttons.getFirst();
				Vector2f press = new Vector2f(button.left() + button.width() * 0.6F, button.top() + 9);
				this.pointer = this.time < 3 ? move(start, end, (this.time - 0.7F) / 2)
						: this.time < 5 ? move(end, press, this.time - 3) : move(press, start, this.time - 5);

				if (this.draft.mouse && before > 0 && this.time < 5) {
					scene.brush(last, this.pointer);

					if (this.time >= 4.3F && before < 4.3F) {
						scene.shakeOff(button);
					}
				}

				scene.haste = this.time > 5 ? comeBack : 1;
				this.repeatAfter(8);
			}
			default -> {
			}
		}
	}

	private boolean isClosed() {
		return this.topic.equals("memory") && this.time > 2.8F && this.time < 3.6F;
	}

	/** Whether this frame is the one at that point of a move. */
	private boolean passes(float before, float moment) {
		return before % SECONDS_PER_MOVE < moment && this.time % SECONDS_PER_MOVE >= moment;
	}

	private void sweep(SnowScene scene, Vector2f from, Vector2f to, boolean touches) {
		Vector2f last = this.pointer;
		this.pointer = move(from, to, (this.time - 3) / 2);

		if (touches && this.time > 3) {
			scene.brush(last, this.pointer);
		}

		this.repeatAfter(6);
	}

	private void repeatAfter(float seconds) {
		if (this.time > seconds) {
			this.startOver();
		}
	}

	private static Vector2f move(Vector2f from, Vector2f to, float progress) {
		return new Vector2f(from).lerp(to, (float) Mth.smoothstep(Math.clamp(progress, 0.0F, 1.0F)));
	}

	private void extractScene(GuiGraphicsExtractor graphics, SnowScene scene, ScreenRectangle area, boolean snows,
			List<ScreenRectangle> ledges, float seconds, Runnable windows) {
		scene.snowfall = Mth.approach(scene.snowfall, snows ? 1 : 0, seconds * 3);
		graphics.enableScissor(area.left(), area.top(), area.right(), area.bottom());
		graphics.fill(area.left(), area.top(), area.right(), area.bottom(), BACKGROUND);

		// The three small places have no room for a floor.
		if (!this.topic.equals("when")) {
			graphics.fill(area.left(), area.bottom() - 5, area.right(), area.bottom(), SHADE);
			graphics.fill(area.left(), area.bottom() - 5, area.right(), area.bottom() - 3, SNOW);
		}

		Snowfall.attempt(() -> {
			scene.advance(seconds);
			scene.extractFalling(graphics, area);
			scene.extractIcicles(graphics);
		});
		windows.run();
		Snowfall.attempt(() -> {
			scene.matchPiles(ledges);
			scene.extractSettled(graphics);
		});
		graphics.disableScissor();
	}

	private void extractWindow(GuiGraphicsExtractor graphics, ScreenRectangle window) {
		int left = window.left();
		int top = window.top();
		int right = window.right();
		int bottom = window.bottom();
		// The colors of the game's own windows.
		extractRounded(graphics, left, top, window.width(), window.height(), 0xFF000000);
		graphics.fill(left + 1, top + 1, right - 1, bottom - 1, 0xFF555555);
		graphics.fill(left + 1, top + 1, right - 3, bottom - 3, 0xFFFFFFFF);
		graphics.fill(left + 3, top + 3, right - 3, bottom - 3, 0xFFC6C6C6);

		Component title = Component.translatable(switch (this.topic) {
			case "warmFurnaces" -> "container.furnace";
			case "otherMods" -> TEXT + "other_window";
			default -> "container.inventory";
		});
		graphics.text(Minecraft.getInstance().font, title, left + 8, top + 7, 0xFF404040, false);
		int y = top + SLOTS_TOP;

		if (this.topic.equals("warmFurnaces")) {
			int x = left + window.width() / 2 - 44;
			Drawing.sprite(graphics, SLOT, x, y, 18, 18);
			Drawing.sprite(graphics, FLAME, x + 21, y + 2, 14, 14);
			Drawing.sprite(graphics, ARROW, x + 40, y + 1, 24, 16);
			Drawing.sprite(graphics, SLOT, x + 70, y, 18, 18);
		} else if (this.topic.equals("otherMods")) {
			graphics.fill(left + 8, y, right - 8, y + 7, 0xFF8B8B8B);
			graphics.fill(left + 8, y + 10, right - 30, y + 17, 0xFF8B8B8B);
		} else {
			for (int slot = 0; slot < slotCount(window); slot++) {
				Drawing.sprite(graphics, SLOT, slotLeft(window, slot), y, 18, 18);
			}
		}
	}

	private static void extractButton(GuiGraphicsExtractor graphics, ScreenRectangle button, String label, boolean hovered) {
		Identifier sprite = Identifier.withDefaultNamespace(hovered ? "widget/button_highlighted" : "widget/button");
		Drawing.sprite(graphics, sprite, button.left(), button.top(), button.width(), button.height());
		graphics.centeredText(Minecraft.getInstance().font, Component.translatable(label), button.left() + button.width() / 2, button.top() + (button.height() - 8) / 2, SNOW);
	}

	private static void extractPointer(GuiGraphicsExtractor graphics, int x, int y) {
		for (int row = 0; row < POINTER.length; row++) {
			for (int column = 0; column < POINTER[row].length(); column++) {
				char pixel = POINTER[row].charAt(column);

				if (pixel != ' ') {
					graphics.fill(x + column, y + row, x + column + 1, y + row + 1, pixel == '1' ? 0xFF000000 : 0xFFFFFFFF);
				}
			}
		}
	}

	private static void extractRounded(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int color) {
		graphics.fill(x + 1, y, x + width - 1, y + height, color);
		graphics.fill(x, y + 1, x + width, y + height - 1, color);
	}
}
