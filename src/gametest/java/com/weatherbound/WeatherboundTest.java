package com.weatherbound;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.gui.YACLScreen;
import dev.isxander.yacl3.gui.controllers.PopupControllerScreen;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.FurnaceScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
//? if >=1.21.2
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
//? if >=1.21.9 {
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
//?} else {
/*import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
*///?}

/** Checks that screens get snowed on only while snow falls on the player, and takes pictures of the usual ones. */
public class WeatherboundTest implements FabricClientGameTest {
	private static final int SECOND = 20;

	private ClientGameTestContext context;
	private TestServerContext server;

	@Override
	public void runTest(ClientGameTestContext context) {
		this.context = context;
		context.getInput().resizeWindow(1920, 1080);
		context.runOnClient(minecraft -> minecraft.options.guiScale().set(3));
		thinning();
		handEditedSettings();
		this.settingsOfOlderVersions();

		if (Weatherbound.config().density != 60) {
			throw new AssertionError("Snow should be 40% thinner unless the player wants more");
		}

		// Enough to look at a change to the preview, without the minutes that the rest takes.
		if ("preview".equals(System.getenv("WEATHER_PART"))) {
			this.russian();
			this.preview();
			return;
		}

		if (System.getenv("WEATHER_PART") == null || "languages".equals(System.getenv("WEATHER_PART"))) {
			this.languages();

			if (System.getenv("WEATHER_PART") != null) {
				return;
			}
		}

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			this.server = world.getServer();
			//? if >=26.2
			world.getConnection().waitForChunksRender();
			//? elif >=26.1
			//world.getClientLevel().waitForChunksRender();
			//? else
			//world.getClientWorld().waitForChunksRender();
			this.run("gamemode survival @a");
			this.run("time set noon");

			this.biome("plains");
			this.snowfallWithWeather("rain", 0);
			this.biome("snowy_plains");
			this.snowfallWithWeather("clear", 0);
			this.snowfallWithWeather("rain", 1);
			this.picture("thin", inventory());

			this.run("execute at @a run setblock ~ ~4 ~ stone");
			this.expectSnowfall(0);
			this.pictureWithoutSnow(inventory());
			this.run("execute at @a run setblock ~ ~4 ~ air");
			this.expectSnowfall(1);

			context.runOnClient(minecraft -> {
				for (int tick = 0; tick < 120 * SECOND; tick++) {
					Weatherbound.tick(minecraft);
				}

				// None that the pointer could knock over, and no paw prints in the drifts, before it is time for them.
				Snowfall.scene().snowmanChance = 0;
				Snowfall.scene().foxChance = 0;
			});

			// The two halves can run at the same time, in two copies of the project.
			String part = System.getenv("WEATHER_PART");

			if (!"second".equals(part)) {
				this.screens();
				this.sweeping();
				this.newIdeas();
				this.memory();
				this.fox();
			}

			if ("first".equals(part)) {
				return;
			}

			context.runOnClient(minecraft -> minecraft.options.guiScale().set(2));
			context.getInput().resizeWindow(1280, 720);
			this.pressing();
			this.furnace();
			this.blizzard();
			this.presets();
			this.settings();

			this.biome("plains");
			this.snowfallWithWeather("clear", 0);
			this.set(config -> config.when = SnowConfig.When.ALWAYS);
			this.expectSnowfall(1);
			this.set(config -> config.when = SnowConfig.When.NEVER);
			this.expectSnowfall(0);
			this.set(config -> config.when = SnowConfig.When.ALWAYS);
		}

		this.expectSnowfall(1);
		this.picture("main_menu", TitleScreen::new);
		this.set(config -> config.mainMenu = false);
		this.expectSnowfall(0);
	}

	/** Four flakes, one of them across the edges of the picture. */
	private static void thinning() {
		int[] pixels = new int[64];

		for (int pixel : new int[] {0, 7, 56, 63, 18, 27, 21, 44, 45}) {
			pixels[pixel] = 0xFFFFFFFF;
		}

		for (int density : new int[] {0, 25, 50, 75, 100}) {
			int[] left = pixels.clone();
			ThinnedSnow.lost(pixels, 8, density).forEach(pixel -> left[pixel] = 0);
			int flakes = (left[0] & left[7] & left[56] & left[63] & 1) + (left[18] & left[27] & 1) + (left[21] & 1) + (left[44] & left[45] & 1);
			int parts = (left[0] | left[7] | left[56] | left[63]) & 1;
			parts += ((left[18] | left[27]) & 1) + (left[21] & 1) + ((left[44] | left[45]) & 1);

			if (flakes != density / 25 || parts != flakes) {
				throw new AssertionError(flakes + " whole flakes and pieces of " + parts + " are left at " + density + "%");
			}
		}
	}

	private static void handEditedSettings() {
		SnowConfig config = new SnowConfig();
		config.growSeconds = 0;
		config.size = -5;
		config.density = 900;
		config.when = null;
		config.hiddenOn = null;

		config.keepWithinBounds();

		if (config.growSeconds != 5 || config.size != 50 || config.density != 100 || config.when != SnowConfig.When.ON_ME || config.hiddenOn == null) {
			throw new AssertionError("Settings are out of bounds");
		}
	}

	private void set(Consumer<SnowConfig> change) {
		this.context.runOnClient(minecraft -> {
			change.accept(Weatherbound.config());
			Weatherbound.save();
		});
	}

	private void reset() {
		this.set(config -> {
			try {
				for (Field field : SnowConfig.class.getFields()) {
					field.set(config, field.get(new SnowConfig()));
				}
			} catch (IllegalAccessException exception) {
				throw new AssertionError(exception);
			}
		});
	}

	/** The file of the versions that used another library, with a setting that is no longer there and without the newest ones. */
	private void settingsOfOlderVersions() {
		this.context.runOnClient(minecraft -> {
			try {
				Files.writeString(FabricLoader.getInstance().getConfigDir().resolve("weatherbound.json"),
						"{\"density\": 30, \"speed\": 9000, \"color\": 16756944, \"snowballs\": true, \"when\": \"ALWAYS\", \"hiddenOn\": [\"fancymenu\"], \"gone\": 1}");
			} catch (IOException exception) {
				throw new AssertionError(exception);
			}

			Weatherbound.load();
			SnowConfig config = Weatherbound.config();
			check(config.density == 30 && config.speed == 300 && config.color == 0xFFB0D0 && config.snowballs && config.fox
					&& config.when == SnowConfig.When.ALWAYS && config.hiddenOn.equals(List.of("fancymenu")), "Settings of an older version are lost");
			Weatherbound.save();
			config.density = 1;
			Weatherbound.load();
			check(Weatherbound.config().density == 30 && Weatherbound.config().color == 0xFFB0D0, "Settings are not saved");
		});
		this.reset();
	}

	private void russian() {
		// Large modpacks can crash on a reload of their own accord, so those are tested without one.
		if (FabricLoader.getInstance().isDevelopmentEnvironment()) {
			this.language("ru_ru");
		}
	}

	private void language(String code) {
		this.context.runOnClient(minecraft -> {
			minecraft.getLanguageManager().setSelected(code);
			minecraft.reloadResourcePacks();
		});
		this.context.waitTicks(SECOND);
		this.context.waitFor(minecraft -> /*? if >=26.2 {*/minecraft.gui.overlay()/*?} else {*//*minecraft.getOverlay()*//*?}*/ == null, ClientGameTestContext.NO_TIMEOUT);
	}

	/** Every translation has every text, and in the smallest usual window the names still fit beside their values. */
	private void languages() {
		this.context.getInput().resizeWindow(854, 480);
		this.context.runOnClient(minecraft -> minecraft.options.guiScale().set(2));
		Set<String> texts = texts("en_us");

		for (String code : List.of("ru_ru", "uk_ua", "de_de", "fr_fr", "es_es", "pt_br", "pl_pl", "it_it", "zh_cn", "ja_jp", "ko_kr", "en_us")) {
			check(texts(code).containsAll(texts), code + " lacks some texts");
			this.language(code);
			SettingsScreen settings = this.openSettings(0);
			this.context.runOnClient(minecraft -> {
				settings.options.forEach((name, option) -> fits(minecraft, code, option.name(), name.equals("hiddenOn") ? 170 : name.equals("when") ? 110 : 190));
				settings.presets.values().forEach(preset -> fits(minecraft, code, preset.name(), 150));

				for (SnowConfig.When when : SnowConfig.When.values()) {
					fits(minecraft, code, Component.translatable("weatherbound.when." + when.name().toLowerCase(Locale.ROOT)), 110);
				}

				for (String place : List.of("outdoors", "indoors", "clear")) {
					fits(minecraft, code, Component.translatable("weatherbound.preview.place." + place), 104);
				}
			});

			for (int tab = 0; tab < 4; tab++) {
				this.context.runOnClient(minecraft -> yacl(minecraft).tabNavigationBar.selectTab(yacl(minecraft).tabNavigationBar.getTabs().indexOf(yacl(minecraft).tabManager.getCurrentTab()) + 1 & 3, false));
				this.context.waitTicks(4);
				this.context.takeScreenshot(code + "_" + (tab + 1 & 3));
			}
		}

		this.context.runOnClient(minecraft -> minecraft.options.guiScale().set(3));
		this.context.getInput().resizeWindow(1920, 1080);
		this.close();
	}

	private static void fits(Minecraft minecraft, String code, Component text, int width) {
		check(minecraft.font.width(text) <= width, code + ": " + text.getString() + " is " + minecraft.font.width(text) + " wide, with room for " + width);
	}

	private static Set<String> texts(String code) {
		try (var reader = new InputStreamReader(SnowConfig.class.getResourceAsStream("/assets/weatherbound/lang/" + code + ".json"), StandardCharsets.UTF_8)) {
			return JsonParser.parseReader(reader).getAsJsonObject().keySet();
		} catch (IOException exception) {
			throw new AssertionError(exception);
		}
	}

	private SettingsScreen openSettings(int tab) {
		SettingsScreen settings = this.context.computeOnClient(minecraft -> new SettingsScreen());
		this.context.setScreen(() -> settings.build().generateScreen(null));
		this.context.getInput().setCursorPos(1, 1);
		this.context.runOnClient(minecraft -> yacl(minecraft).tabNavigationBar.selectTab(tab, false));
		this.context.waitTicks(5);
		return settings;
	}

	private static YACLScreen yacl(Minecraft minecraft) {
		return (YACLScreen) screen(minecraft);
	}

	private float snow(Preview preview) {
		return this.context.computeOnClient(minecraft -> {
			float snow = 0;

			for (float height : preview.scenes.getFirst().piles.getFirst().heights) {
				snow += height;
			}

			return snow;
		});
	}

	private void show(SettingsScreen settings, String topic, int ticks) {
		this.context.runOnClient(minecraft -> settings.describe(yacl(minecraft).tabManager.getCurrentTab(), topic));
		this.context.waitTicks(ticks);
		this.context.takeScreenshot("preview_" + topic);
	}

	@SuppressWarnings("unchecked")
	private void preview() {
		SettingsScreen first = this.openSettings(0);
		SettingsScreen settings = first;
		Preview preview = settings.preview;
		check(settings.options.size() == SnowConfig.class.getFields().length, "Some settings are not on the screen");
		this.expectSnowOnScreen(false);
		this.context.takeScreenshot("settings_0");
		double scale = this.context.computeOnClient(minecraft -> (double) minecraft.getWindow().getGuiScale());
		this.context.getInput().setCursorPos(133 * scale, 98 * scale);
		this.context.waitTicks(2 * SECOND);
		this.context.takeScreenshot("preset_hovered");
		check(preview.draft.density == 100 && first.options.get("density").pendingValue().equals(60), "A preset cannot be looked at before it is applied");
		// The color square, which moves to the left if the opacity is written after it.
		this.context.getInput().setCursorPos((SettingsScreen.NEEDS_ALPHA ? 319 : 331) * scale, 296 * scale);
		this.context.waitTicks(5);
		this.context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		this.context.waitTicks(SECOND);
		this.context.takeScreenshot("color_picker");
		check(this.context.computeOnClient(minecraft -> screen(minecraft) instanceof PopupControllerScreen), "The color picker is not open");
		this.expectSnowOnScreen(false);
		settings = this.openSettings(0);
		SettingsScreen again = settings;
		preview = settings.preview;
		this.context.runOnClient(minecraft -> {
			again.presets.get(Preset.BLIZZARD).action().accept(yacl(minecraft), again.presets.get(Preset.BLIZZARD));
		});
		this.context.waitTicks(3 * SECOND);
		this.context.takeScreenshot("preview_blizzard_preset");
		check(preview.draft.density == 100 && preview.draft.wind == 50, "The preview does not follow the sliders");
		check(Weatherbound.config().density == 60, "The preview changes the settings themselves");

		settings = this.openSettings(1);
		preview = settings.preview;
		this.context.takeScreenshot("settings_1");
		float full = this.snow(preview);
		this.show(settings, "growSeconds", 2 * SECOND);
		float growing = this.snow(preview);
		check(growing < full * 0.8F, "Growing starts with " + growing + " of " + full);
		this.context.waitTicks(3 * SECOND);
		check(this.snow(preview) > growing, "Nothing grows in the preview");

		settings = this.openSettings(2);
		preview = settings.preview;
		this.context.takeScreenshot("settings_2");
		full = this.snow(preview);
		this.context.waitTicks(2 * SECOND);
		this.context.takeScreenshot("preview_mouse");
		this.context.waitTicks(SECOND);
		check(this.snow(preview) < full * 0.7F, "The pointer in the preview sweeps nothing");
		this.context.waitTicks(SECOND + 4);
		this.context.takeScreenshot("preview_mouse_press");
		this.show(settings, "warmFurnaces", 4 * SECOND);
		check(this.snow(preview) < full * 0.7F, "Nothing melts in the preview");
		this.show(settings, "blizzard", 2 * SECOND);
		this.show(settings, "slides", 3 * SECOND);

		this.show(settings, "itemMoves", SECOND + 6);
		SettingsScreen alive = settings;
		this.context.runOnClient(minecraft -> ((Option<Boolean>) alive.options.get("snowballs")).requestSet(true));
		this.show(settings, "snowballs", SECOND + 16);
		this.show(settings, "tooltips", 3 * SECOND);
		this.show(settings, "memory", 2 * SECOND + 6);
		this.context.waitTicks(SECOND);
		check(preview.scenes.getFirst().piles.isEmpty(), "The window in the preview does not close");
		this.context.waitTicks(SECOND);
		this.context.takeScreenshot("preview_memory_open");
		check(this.snow(preview) < full * 0.85F, "The preview forgets what was swept");
		this.show(settings, "fox", 2 * SECOND);
		check(preview.scenes.getFirst().piles.getFirst().fox != null, "No fox in the preview");
		this.context.waitTicks(2 * SECOND);
		check(preview.scenes.getFirst().piles.getFirst().fox == null, "The fox in the preview is not shy");
		this.show(settings, "icicles", 2 * SECOND + 10);
		this.show(settings, "snowman", 2 * SECOND);
		check(preview.scenes.getFirst().piles.getFirst().snowman >= 0, "No snowman in the preview");
		this.context.waitTicks(3 * SECOND - 10);
		check(preview.scenes.getFirst().piles.getFirst().snowman < 0, "The snowman in the preview does not fall apart");

		settings = this.openSettings(3);
		preview = settings.preview;
		this.context.waitTicks(SECOND);
		this.context.takeScreenshot("settings_3");
		List<SnowScene> places = preview.scenes;
		check(this.context.computeOnClient(minecraft -> places.get(0).snowfall == 1 && places.get(1).snowfall == 0 && places.get(2).snowfall == 0), "Snow in the wrong places");

		for (String topic : List.of("inventories", "gameMenus", "otherMods", "mainMenu")) {
			this.show(settings, topic, SECOND);
		}

		// Small windows have little room for the preview and the text under it.
		this.context.getInput().resizeWindow(854, 480);

		for (int tab = 0; tab < 4; tab++) {
			this.openSettings(tab);
			this.context.getInput().setCursorPos(150, 230);
			this.context.waitTicks(SECOND);
			this.context.takeScreenshot("small_" + tab);
		}

		this.show(this.openSettings(3), "gameMenus", SECOND);
		this.context.getInput().setCursorPos(1, 1);
		this.context.getInput().resizeWindow(1920, 1080);
		this.close();
	}

	private void settings() {
		this.set(config -> config.density = 100);
		this.picture("densest", inventory());
		this.set(config -> {
			config.density = 30;
			config.size = 200;
			config.wind = 60;
			config.pileHeight = 200;
			config.color = 0xFFB0D0;
			config.overhang = false;
		});
		this.picture("pink_blizzard", inventory());
		this.reset();

		this.set(config -> config.inventories = false);
		this.pictureWithoutSnow(inventory());
		this.reset();
		this.set(config -> config.hiddenOn.add(InventoryScreen.class.getSimpleName().toLowerCase(Locale.ROOT)));
		this.pictureWithoutSnow(inventory());
		this.reset();

		this.russian();
		this.preview();

		this.context.getInput().resizeWindow(1280, 720);

		OtherMods.replaceBackground = true;
		this.picture("replaced_background", () -> new PauseScreen(true));
		OtherMods.replaceBackground = false;
		OtherMods.moveScreen = true;
		this.picture("moved", inventory());
		OtherMods.moveScreen = false;
		OtherMods.hideButtons = true;
		this.picture("hidden_buttons", () -> new PauseScreen(true));
		OtherMods.hideButtons = false;
	}

	/** The snow on the first window that is open. */
	private float snow() {
		return this.context.computeOnClient(minecraft -> {
			float snow = 0;

			for (float height : Snowfall.scene().piles.getFirst().heights) {
				snow += height;
			}

			return snow;
		});
	}

	private int crunches(Runnable action) {
		List<String> crunches = Collections.synchronizedList(new ArrayList<>());
		SoundEventListener listener = (sound, event, range/*? if >=26.4 {*/, stream/*?}*/) -> {
			if (sound/*? if >=1.21.11 {*/.getIdentifier()/*?} else {*//*.getLocation()*//*?}*/.getPath().equals("block.snow.step") && sound.getSource() == SoundSource./*? if >=1.21.6 {*/UI/*?} else {*//*MASTER*//*?}*/) {
				crunches.add("crunch");
			}
		};
		this.context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
		action.run();
		this.context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
		return crunches.size();
	}

	private static Screen screen(Minecraft minecraft) {
		//? if >=26.2
		return minecraft.gui.screen();
		//? else
		//return minecraft.screen;
	}

	private static void check(boolean condition, String otherwise) {
		if (!condition) {
			throw new AssertionError(otherwise);
		}
	}

	/** Opening a screen moves the pointer to where the real mouse is, so it can only be put in its place afterwards. */
	private void openInventory(int pointerX) {
		this.context.setScreen(inventory());
		this.context.getInput().setCursorPos(pointerX, 5);
	}

	private void sweep() {
		for (int x = 480; x <= 800; x += 16) {
			this.context.getInput().setCursorPos(x, 186);
			this.context.waitTick();
		}
	}

	private void sweeping() {
		this.set(config -> config.slides = false);
		this.openInventory(480);
		this.context.waitTicks(5);
		float before = this.snow();
		int crunches = this.crunches(() -> {
			this.sweep();
			this.context.takeScreenshot("swept");
		});
		check(this.snow() < before * 0.75F && this.snow() > before * 0.3F, "The pointer left " + this.snow() + " of " + before);
		System.out.println("ALIVE sweep crunches=" + crunches + " snow " + before + " -> " + this.snow());
		check(crunches > 0, "Sweeping makes no sound");
		this.close();

		this.set(config -> {
			config.mouse = false;
			config.volume = 0;
		});
		this.openInventory(480);
		this.context.waitTicks(5);
		float untouched = this.snow();
		this.sweep();
		check(this.snow() >= untouched, "The pointer sweeps although that is turned off, " + untouched + " -> " + this.snow());
		this.close();
		this.reset();
	}

	/** Presses the mouse there and returns how much snow that cost. The pointer comes in from the side, so as not to sweep any. */
	private float shakenOffAt(int x, int y) {
		this.context.getInput().setCursorPos(x, y);
		this.context.waitTicks(2);
		float before = this.snow();
		this.context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		this.context.waitTicks(2);
		return before - this.snow();
	}

	private static SnowPile pile() {
		return Snowfall.scene().piles.getFirst();
	}

	/** Whatever its form and length, an icicle is in one piece and stays under its window. */
	private static void icicleForms() {
		for (int seed = 0; seed < 5000; seed++) {
			Random shape = new Random(seed);
			List<Icicle> icicles = new ArrayList<>();
			Icicle.add(icicles, shape, 6, shape.nextFloat(5, 18), 1);

			for (Icicle icicle : icicles) {
				for (int length = 2; length <= Math.round(icicle.limit); length++) {
					for (int y = 0; y < length; y++) {
						int left = icicle.left(y, length);
						int right = icicle.right(y, length);
						check(left < right && icicle.column + left >= 0 && right <= 5, "An icicle sticks out: " + seed);
						check(y == 0 || left < icicle.right(y - 1, length) && right > icicle.left(y - 1, length), "An icicle is in pieces: " + seed);
					}
				}
			}
		}
	}

	/** Items that move, tooltips, snowballs, icicles and the snowman, all on a window of 176 by 166 in the middle of 640 by 360. */
	private void newIdeas() {
		icicleForms();
		this.set(config -> {
			config.slides = false;
			config.snowballs = true;
		});
		this.context.runOnClient(minecraft -> {
			Snowfall.scene().snowmanChance = 1;
			minecraft.player.getInventory().setItem(9, new ItemStack(Items.DIAMOND, 64));
			minecraft.player.getInventory().setItem(10, new ItemStack(Items.LAVA_BUCKET));
			minecraft.player.getInventory().setItem(11, new ItemStack(Items.DIAMOND));
			minecraft.player.getInventory().setItem(15, new ItemStack(Items.EMERALD));
		});
		this.server.runOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
			player.getInventory().setItem(9, new ItemStack(Items.DIAMOND, 64));
			player.getInventory().setItem(10, new ItemStack(Items.LAVA_BUCKET));
			player.getInventory().setItem(11, new ItemStack(Items.DIAMOND));
			player.getInventory().setItem(15, new ItemStack(Items.EMERALD));
		});
		this.openInventory(5);
		this.context.waitTicks(5);
		check(this.context.computeOnClient(minecraft -> pile().snowman >= 0), "There is no snowman");
		check(this.context.computeOnClient(minecraft -> pile().icicles.stream().anyMatch(icicle -> icicle.length > 3)), "There are no icicles");
		this.context.takeScreenshot("snowman_icicles");

		// Slots of 18 pixels, the first one 8 pixels into the window and 84 below its top.
		int left = this.context.computeOnClient(minecraft -> ((InventoryScreen) screen(minecraft)).leftPos) * 2;
		int top = this.context.computeOnClient(minecraft -> ((InventoryScreen) screen(minecraft)).topPos) * 2;
		this.context.getInput().setCursorPos(left + 32, top + 184);
		this.context.waitTicks(6 * SECOND);
		check(this.context.computeOnClient(minecraft -> SnowyTooltip.SCENE.piles.getFirst().heights[20] > 1), "No snow on the tooltip");
		this.context.takeScreenshot("snowy_tooltip");
		this.context.getInput().setCursorPos(left + 68, top + 184);
		this.context.waitTicks(SECOND);
		this.context.takeScreenshot("hot_tooltip");
		this.context.waitTicks(8 * SECOND);
		check(this.context.computeOnClient(minecraft -> SnowyTooltip.SCENE.piles.getFirst().heights[20] == 0), "Snow stays on a hot item");

		// Two presses in quick succession would count as a double click.
		float single = this.shakenOffAt(left + 104, top + 184);
		this.context.waitTicks(10);
		this.context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		this.context.waitTicks(10);
		float stack = this.shakenOffAt(left + 32, top + 184);
		this.context.takeScreenshot("item_moved");
		System.out.println("IDEAS one item shook off " + single + ", a stack " + stack);
		check(single > 0 && stack > 2 * single, "One item shook off " + single + ", a stack " + stack);
		this.context.waitTicks(10);
		this.context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		this.context.waitTicks(10);
		check(this.context.computeOnClient(minecraft -> minecraft.player.inventoryMenu.getCarried().isEmpty()), "An item is still on the pointer");
		// Far from the slots above, where hardly any snow is left to fall.
		this.context.getInput().setCursorPos(left + 248, top + 184);
		this.context.waitTicks(2);
		float before = this.snow();
		// The keys that a test holds down do not get into its clicks.
		this.context.runOnClient(minecraft -> {
			//? if >=1.21.9 {
			MouseButtonEvent click = new MouseButtonEvent((left + 248) / 2.0, (top + 184) / 2.0, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, InputConstants.MOD_SHIFT));
			screen(minecraft).mouseClicked(click, false);
			screen(minecraft).mouseReleased(click);
			//?} else {
			/*try {
				// Found by what it takes, as its name is another one outside of a development environment.
				var click = Arrays.stream(AbstractContainerScreen.class.getDeclaredMethods())
						.filter(method -> Arrays.equals(method.getParameterTypes(), new Class<?>[] {Slot.class, int.class, int.class, ContainerInput.class})).findFirst().orElseThrow();
				click.setAccessible(true);
				click.invoke(screen(minecraft), minecraft.player.inventoryMenu.getSlot(15), 15, 0, ContainerInput.QUICK_MOVE);
			} catch (ReflectiveOperationException exception) {
				throw new AssertionError(exception);
			}
			*///?}
		});
		this.context.waitTicks(2);
		float quick = before - this.snow();
		check(this.context.computeOnClient(minecraft -> minecraft.player.inventoryMenu.getCarried().isEmpty() && minecraft.player.getInventory().getItem(15).isEmpty()), "The item did not go to another slot");
		check(quick > 0, "Nothing falls when an item goes straight to another slot");

		this.context.getInput().setCursorPos(left + 200, top - 16);
		this.context.waitTicks(10);
		this.context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		// It only flies for a third of a second, which is a few ticks on a busy computer.
		this.context.waitTick();
		check(this.context.computeOnClient(minecraft -> !Snowfall.scene().snowballs.isEmpty()), "No snowball");
		this.context.takeScreenshot("snowball_flying");
		this.context.waitTicks(8);
		this.context.takeScreenshot("snowball_hit");
		check(this.context.computeOnClient(minecraft -> pile().heights[98] < 1.5F), "The snowball knocked nothing off");

		this.context.getInput().setCursorPos(left - 10, top + 338);
		this.context.waitTick();

		for (int x = -10; x <= 370; x += 20) {
			this.context.getInput().setCursorPos(left + x, top + 338);
			this.context.waitTick();
		}

		this.context.takeScreenshot("icicles_broken");
		check(this.context.computeOnClient(minecraft -> pile().icicles.stream().allMatch(icicle -> icicle.length < 2)), "Icicles do not break");
		this.context.getInput().setCursorPos(5, 5);
		this.close();

		this.set(config -> {
			config.icicles = false;
			config.snowman = false;
			config.tooltips = false;
			config.itemMoves = false;
			config.snowballs = false;
		});
		this.openInventory(5);
		this.context.waitTicks(5);
		check(this.context.computeOnClient(minecraft -> pile().icicles.isEmpty() && pile().snowman < 0), "Icicles or a snowman although they are turned off");
		this.context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		this.context.waitTicks(2);
		check(this.context.computeOnClient(minecraft -> Snowfall.scene().snowballs.isEmpty()), "A snowball although they are turned off");
		this.close();
		this.context.runOnClient(minecraft -> Snowfall.scene().snowmanChance = 1 / 6.0F);
		this.run("clear @a");
		this.reset();
	}

	private float openAfterSweeping() {
		this.openInventory(480);
		this.context.waitTicks(5);
		this.sweep();
		float swept = this.snow();
		this.close();
		this.openInventory(5);
		this.context.waitTicks(3);
		return this.snow() / swept;
	}

	private void memory() {
		this.set(config -> config.slides = false);
		float again = this.openAfterSweeping();
		this.context.takeScreenshot("remembered");
		this.close();
		this.context.runOnClient(minecraft -> {
			for (int tick = 0; tick < 50 * SECOND; tick++) {
				Weatherbound.tick(minecraft);
			}
		});
		this.openInventory(5);
		this.context.waitTicks(3);
		float later = this.snow();
		this.close();
		this.set(config -> config.memory = false);
		float forgotten = this.openAfterSweeping();
		System.out.println("MEMORY again " + again + " forgotten " + forgotten);
		check(again < 1.2F, "Swept snow is back at once: " + again);
		check(forgotten > 1.3F, "Swept snow stays away although that is turned off: " + forgotten);
		check(later > this.snow() * 0.95F, "Swept snow never comes back");
		this.close();
		this.reset();
	}

	private void fox() {
		this.set(config -> config.slides = false);
		this.context.runOnClient(minecraft -> Snowfall.scene().foxChance = 1);
		this.openInventory(5);
		this.context.waitTicks(3);
		check(this.context.computeOnClient(minecraft -> Snowfall.scene().loose.isEmpty() && pile().fox == null), "A fox ran before the window opened");
		this.context.waitFor(minecraft -> !Snowfall.scene().piles.isEmpty() && pile().fox != null, 7 * SECOND);
		float before = this.snow();

		for (int picture = 0; picture < 8; picture++) {
			this.context.takeScreenshot("fox_" + picture);
			this.context.waitTicks(picture < 4 ? 2 : 14);
		}

		this.context.waitFor(minecraft -> pile().fox == null, 4 * SECOND);
		this.context.takeScreenshot("fox_tracks");
		check(this.snow() < before, "The fox leaves no tracks");
		this.close();

		// Only the one that is sent below.
		this.context.runOnClient(minecraft -> Snowfall.scene().foxChance = 0);
		this.openInventory(5);
		this.context.waitTicks(3);
		this.context.runOnClient(minecraft -> pile().sendFox(1));
		this.context.waitTicks(24);
		int left = this.context.computeOnClient(minecraft -> ((InventoryScreen) screen(minecraft)).leftPos + 2 + Math.round(pile().fox.column));
		int top = this.context.computeOnClient(minecraft -> ((InventoryScreen) screen(minecraft)).topPos);
		this.context.getInput().setCursorPos(left * 2, top * 2 - 40);

		for (int picture = 0; picture < 4; picture++) {
			this.context.waitTicks(3);
			this.context.takeScreenshot("fox_dive_" + picture);
		}

		this.context.waitTicks(6);
		check(this.context.computeOnClient(minecraft -> pile().fox == null), "The fox is not shy");
		this.context.getInput().setCursorPos(5, 5);
		this.context.waitTicks(2);
		this.context.runOnClient(minecraft -> {
			Weatherbound.config().fox = false;
			pile().sendFox(-1);
		});
		check(this.context.computeOnClient(minecraft -> pile().fox == null), "A fox although they are turned off");
		check(this.context.computeOnClient(minecraft -> {
			SnowScene scene = Snowfall.scene();
			SnowPile.Memory memory = new SnowPile.Memory(new float[100], new float[0], 50, false, scene.snowed);
			float cover = scene.cover;
			boolean stands = new SnowPile(scene, new ScreenRectangle(0, 50, 100, 80), memory).snowman == 50;
			scene.cover = 0.1F;
			boolean melted = new SnowPile(scene, new ScreenRectangle(0, 50, 100, 80), memory).snowman < 0;
			scene.cover = cover;
			return stands && melted;
		}), "A snowman is not remembered, or stands on hardly any snow");
		this.close();
		this.context.runOnClient(minecraft -> Snowfall.scene().foxChance = 1 / 5.0F);
		this.reset();
	}

	private void pressing() {
		this.set(config -> config.slides = false);
		this.context.getInput().setCursorPos(5, 5);
		this.context.setScreen(() -> new PauseScreen(true));
		this.context.waitTicks(5);
		int[] button = this.context.computeOnClient(minecraft -> {
			AbstractWidget options = Screens.getWidgets(screen(minecraft)).stream().filter(widget -> widget.getMessage().equals(Component.translatable("menu.options"))).findFirst().orElseThrow();
			return new int[] {(options.getX() + options.getWidth() / 2) * 2, (options.getY() + 10) * 2};
		});
		this.context.getInput().setCursorPos(button[0], button[1]);
		this.context.waitTicks(2);
		this.context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		this.context.waitForScreen(OptionsScreen.class);
		check(this.context.computeOnClient(minecraft -> !Snowfall.scene().loose.isEmpty()), "A pressed button keeps its snow");
		this.context.waitTicks(3);
		this.context.takeScreenshot("pressed");
		this.context.getInput().setCursorPos(5, 5);
		this.close();
		this.reset();
	}

	private void furnace() {
		this.run("execute at @a run setblock ~2 ~ ~ minecraft:furnace[lit=true]{BurnTime:20000s,lit_time_remaining:20000s,lit_total_time:20000s}");
		this.server.runOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
			player.openMenu((MenuProvider) player.level().getBlockEntity(player.blockPosition().offset(2, 0, 0)));
		});
		this.context.waitForScreen(FurnaceScreen.class);
		this.context.waitTicks(3 * SECOND);
		check(this.snow() > 0, "Snow vanishes from a furnace instead of melting");
		this.context.takeScreenshot("melting");
		this.context.waitTicks(7 * SECOND);
		check(this.snow() == 0, "Snow stays on a burning furnace");
		this.context.takeScreenshot("melted");
		this.set(config -> config.warmFurnaces = false);
		this.context.waitTicks(5);
		check(this.snow() > 0, "Snow melts although that is turned off");
		this.close();
		this.reset();
	}

	private void blizzard() {
		this.run("weather thunder");
		this.server.runOnServer(server -> server.getAllLevels().forEach(level -> {
			level.setRainLevel(0.99F);
			level.setThunderLevel(0.99F);
		}));
		this.context.waitFor(minecraft -> Weatherbound.storm() > 0.95F, 15 * SECOND);
		this.picture("blizzard", inventory());
		this.picture("blizzard_pause", () -> new PauseScreen(true));
		this.set(config -> config.blizzard = false);
		this.context.waitFor(minecraft -> Weatherbound.storm() == 0, 4 * SECOND);
		this.reset();
		this.snowfallWithWeather("rain", 1);
		this.context.waitFor(minecraft -> Weatherbound.storm() < 0.01F, 15 * SECOND);
	}

	private void presets() {
		SettingsScreen settings = this.openSettings(0);
		this.context.runOnClient(minecraft -> {
			check(!settings.presets.get(Preset.SNOWFALL).available() && settings.presets.get(Preset.LIGHT).available(), "The usual settings do not count as the middle preset");
			settings.presets.get(Preset.BLIZZARD).action().accept(yacl(minecraft), settings.presets.get(Preset.BLIZZARD));
			check(!settings.presets.get(Preset.BLIZZARD).available() && settings.presets.get(Preset.SNOWFALL).available(), "The buttons do not follow the sliders");
			check(yacl(minecraft).pendingChanges(), "A preset leaves nothing to save");
			check(Weatherbound.config().density == 60, "A preset applies before it is saved");
		});
		this.context.waitTicks(5);
		this.context.takeScreenshot("preset_blizzard");
		this.context.runOnClient(minecraft -> yacl(minecraft).finishOrSave());
		this.context.runOnClient(minecraft -> {
			SnowConfig config = Weatherbound.config();
			check(config.density == 100 && config.speed == 170 && config.wind == 50 && config.pileHeight == 150 && config.growSeconds == 20, "A preset is not saved");
		});
		this.close();
		this.reset();
	}

	private void screens() {
		this.picture("thick", inventory());

		this.openInventory(5);
		this.context.runOnClient(minecraft -> minecraft.player.inventoryMenu.setCarried(new ItemStack(Items.DIAMOND_BLOCK)));
		this.context.getInput().setCursorPos(960, 295);
		this.context.waitTicks(4);
		this.context.takeScreenshot("carried");
		this.context.runOnClient(minecraft -> minecraft.player.inventoryMenu.setCarried(ItemStack.EMPTY));
		this.context.getInput().setCursorPos(5, 5);
		this.close();

		this.crafting();
		this.picture("pause", () -> new PauseScreen(true));
		this.picture("options", () -> new OptionsScreen(new PauseScreen(true), Minecraft.getInstance().options/*? if >=26.1 && <26.3 {*//*, true*//*?}*/));
		this.picture("book", () -> new BookViewScreen(new BookViewScreen.BookAccess(List.of(Component.literal("One"), Component.literal("Two")))));

		for (String tab : List.of("story", "nether", "end", "adventure", "husbandry")) {
			this.run("advancement grant @a only minecraft:" + tab + "/root");
		}

		this.context.waitTicks(10);
		this.picture("advancements", () -> new AdvancementsScreen(Minecraft.getInstance().player.connection.getAdvancements()));

		this.run("gamemode creative @a");
		this.context.waitTicks(10);
		this.picture("creative", () -> new CreativeModeInventoryScreen(Minecraft.getInstance().player, Minecraft.getInstance().player.connection.enabledFeatures(), false));
		// The player did not close that screen, so in older versions clicks would still go to its list of items.
		this.context.runOnClient(minecraft -> minecraft.player.containerMenu = minecraft.player.inventoryMenu);
		this.run("gamemode survival @a");
		this.context.waitTicks(10);

		this.context.runOnClient(minecraft -> minecraft.options.guiScale().set(2));
		this.context.getInput().resizeWindow(1280, 720);
		this.picture("small_pause", () -> new PauseScreen(true));
	}

	private void crafting() {
		this.server.runOnServer(server -> server.getPlayerList().getPlayers().getFirst()
				.openMenu(new SimpleMenuProvider((id, inventory, player) -> new CraftingMenu(id, inventory), Component.translatable("container.crafting"))));
		this.context.waitForScreen(CraftingScreen.class);
		this.context.runOnClient(minecraft -> {
			//~ if >=1.21.2 'CraftingScreen screen = (CraftingScreen)' -> 'AbstractRecipeBookScreen<?> screen = (AbstractRecipeBookScreen<?>)'
			AbstractRecipeBookScreen<?> screen = (AbstractRecipeBookScreen<?>) screen(minecraft);
			screen.recipeBookComponent.toggleVisibility();
			//? if >=26.4
			screen.updateScreenPositions();
			//? else
			//screen.leftPos = screen.recipeBookComponent.updateScreenPosition(screen.width, screen.imageWidth);
		});
		this.context.waitTicks(SECOND);
		this.context.takeScreenshot("crafting");
		this.close();
	}

	private void biome(String biome) {
		this.run("execute at @a run fillbiome ~-12 ~-2 ~-12 ~12 ~12 ~12 minecraft:" + biome);
	}

	private void snowfallWithWeather(String weather, int expected) {
		this.run("weather " + weather);
		// Worlds ease into new weather for five seconds. Skip most of that, but not all: the client only hears of changes.
		// All of them at once, because a dimension added by another mod tells every player when its own rain starts.
		this.server.runOnServer(server -> server.getAllLevels().forEach(level -> level.setRainLevel(weather.equals("clear") ? 0.01F : 0.99F)));
		this.context.waitFor(minecraft -> minecraft.level.isRaining() == weather.equals("rain"), 8 * SECOND);
		this.expectSnowfall(expected);
	}

	private void expectSnowfall(int expected) {
		// Long enough for snow to show up where there should be none.
		this.context.waitTicks(2 * SECOND);
		this.context.waitFor(minecraft -> Math.abs(Weatherbound.snowfall() - expected) < 0.02F, 8 * SECOND);
	}

	private void run(String command) {
		this.server.runCommand(command);
	}

	private static Supplier<Screen> inventory() {
		return () -> new InventoryScreen(Minecraft.getInstance().player);
	}

	private void picture(String name, Supplier<Screen> screen) {
		this.context.setScreen(screen);
		this.context.waitTicks(SECOND);
		this.context.takeScreenshot(name);
		this.expectSnowOnScreen(true);
		this.close();
	}

	private void pictureWithoutSnow(Supplier<Screen> screen) {
		this.context.setScreen(screen);
		this.context.waitTicks(SECOND);
		this.expectSnowOnScreen(false);
		this.close();
	}

	/** The mod's hooks give way to other mods without a word, so a hook that has come loose only shows up here. */
	private void expectSnowOnScreen(boolean expected) {
		this.context.runOnClient(minecraft -> {
			if (Snowfall.finished != expected) {
				throw new AssertionError(screen(minecraft).getClass().getName() + (expected ? " has no snow" : " has snow"));
			}
		});
	}

	private void close() {
		this.context.setScreen(() -> null);
		// Long enough for the next screen to count as newly opened.
		this.context.waitTicks(12);
	}
}
