package com.weatherbound;

import dev.isxander.yacl3.api.ButtonOption;
import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.ListOption;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.OptionGroup;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.ColorControllerBuilder;
import dev.isxander.yacl3.api.controller.ControllerBuilder;
import dev.isxander.yacl3.api.controller.EnumControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.StringControllerBuilder;
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;
import dev.isxander.yacl3.gui.DescriptionWithName;
import dev.isxander.yacl3.gui.OptionDescriptionWidget;
import dev.isxander.yacl3.gui.YACLScreen;
import dev.isxander.yacl3.gui.controllers.PopupControllerScreen;
import java.awt.Color;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.tabs.Tab;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** The settings, on YACL's own screen. The preview is where that screen has room for a picture of the option under the pointer. */
final class SettingsScreen {
	static final String TEXT = "weatherbound.";
	private static final SnowConfig DEFAULTS = new SnowConfig();
	/** The color picker of YACL 3.8.0, the only one for 1.21.9, crashes without a slider for the opacity. That slider changes nothing here. */
	static final boolean NEEDS_ALPHA = FabricLoader.getInstance().getModContainer("yet_another_config_lib_v3")
			.orElseThrow().getMetadata().getVersion().getFriendlyString().startsWith("3.8.0");
	/** What each tab shows until the pointer is over something. */
	private static final List<String> SHOWN_FIRST = List.of("density", "windowPiles", "mouse", "when");

	final Map<String, Option<?>> options = new LinkedHashMap<>();
	final Map<Preset, ButtonOption> presets = new EnumMap<>(Preset.class);
	final Preview preview = new Preview(this);

	static Screen create(@Nullable Screen parent) {
		return new SettingsScreen().build().generateScreen(parent);
	}

	/** Whether it is this mod's settings, or a color picker, which YACL puts on top of them as a screen of its own. */
	static boolean isOpenOn(Screen screen) {
		return screen instanceof PopupControllerScreen || screen instanceof YACLScreen && screen.getTitle().equals(text("title"));
	}

	YetAnotherConfigLib build() {
		OptionGroup flakes = this.group("flakes", "density", this.slider("density", "percent"), this.slider("speed", "percent"), this.slider("size", "percent"),
				this.slider("opacity", "percent"), this.slider("sway", "percent"), this.slider("wind", "percent"), this.slider("layers", "count"),
				this.<Color>option("color", option -> ColorControllerBuilder.create(option).allowAlpha(NEEDS_ALPHA)));
		ConfigCategory piles = category("piles", this.toggle("windowPiles"), this.toggle("buttonPiles"), this.slider("pileHeight", "percent"),
				this.slider("growSeconds", "seconds"), this.toggle("overhang")).build();
		ConfigCategory alive = category("alive")
				.group(this.group("touch", "mouse", this.toggle("mouse"), this.toggle("memory"), this.toggle("itemMoves"), this.toggle("snowballs")))
				.group(this.group("visitors", "snowman", this.toggle("tooltips"), this.toggle("icicles"), this.toggle("snowman"), this.toggle("fox")))
				.group(this.group("weather", "blizzard", this.toggle("warmFurnaces"), this.toggle("blizzard"), this.toggle("slides"), this.slider("volume", "percent")))
				.build();
		ConfigCategory where = category("where",
				this.<SnowConfig.When>option("when", option -> EnumControllerBuilder.create(option).enumClass(SnowConfig.When.class)
						.formatValue(when -> text("when." + when.name().toLowerCase(Locale.ROOT)))),
				this.toggle("inventories"), this.toggle("gameMenus"), this.toggle("otherMods"), this.toggle("mainMenu")).group(this.hiddenOn()).build();
		// The buttons set the sliders, so those have to be there first.
		ConfigCategory falling = category("falling").group(this.presets()).group(flakes).build();

		return YetAnotherConfigLib.createBuilder()
				.title(text("title"))
				.category(falling).category(piles).category(alive).category(where)
				.save(Weatherbound::save)
				.screenInit(screen -> {
					for (int tab = 0; tab < SHOWN_FIRST.size(); tab++) {
						this.describe(screen.tabNavigationBar.getTabs().get(tab), SHOWN_FIRST.get(tab));
					}
				})
				.build();
	}

	/** Shows an option in the right half of the screen as if the pointer was over it. */
	void describe(Tab tab, String name) {
		Option<?> option = this.options.get(name);
		tab.visitChildren(widget -> {
			if (widget instanceof OptionDescriptionWidget description) {
				description.setOptionDescription(DescriptionWithName.of(option.name(), option.description()));
			}
		});
	}

	/** Reads the settings as they are on the screen, saved or not. The topic is that of the preview, which can be a preset. */
	void read(String topic, SnowConfig into) {
		this.options.forEach((name, option) -> write(into, name, option.pendingValue()));

		for (Preset preset : Preset.values()) {
			if (preset.key().equals(topic)) {
				preset.values.forEach((name, value) -> write(into, name, value));
			}
		}
	}

	private OptionGroup presets() {
		OptionGroup.Builder group = OptionGroup.createBuilder().name(text("presets")).description(this.description("density", "presets.description"));

		for (Preset preset : Preset.values()) {
			ButtonOption button = ButtonOption.createBuilder()
					.name(text("presets." + preset.key()))
					.text(text("presets.apply"))
					.description(this.description(preset.key(), "presets.description"))
					.action((screen, option) -> preset.values.forEach((name, value) -> this.slider(name).requestSet(value)))
					.build();
			this.presets.put(preset, button);
			group.option(button);
		}

		Preset.LIGHT.values.keySet().forEach(name -> this.slider(name).addListener((option, value) -> this.updatePresets()));
		this.updatePresets();
		return group.build();
	}

	/** The one that is already set has nothing to do. */
	private void updatePresets() {
		this.presets.forEach((preset, button) -> button.setAvailable(
				!preset.values.entrySet().stream().allMatch(value -> value.getValue().equals(this.slider(value.getKey()).pendingValue()))));
	}

	@SuppressWarnings("unchecked")
	private Option<Integer> slider(String name) {
		return (Option<Integer>) this.options.get(name);
	}

	private Option<Integer> slider(String name, String unit) {
		SnowConfig.Bounds bounds = SnowConfig.field(name).getAnnotation(SnowConfig.Bounds.class);
		Option<Integer> slider = this.option(name, option -> IntegerSliderControllerBuilder.create(option)
				.range(bounds.min(), bounds.max()).step(1).formatValue(value -> Component.translatable(TEXT + "unit." + unit, value)));

		if (name.equals("volume")) {
			slider.addListener((option, value) -> {
				// It also runs when the screen opens or the change is taken back.
				if (option.changed()) {
					SnowScene.crunch(1, value);
				}
			});
		}

		return slider;
	}

	private Option<Boolean> toggle(String name) {
		return this.option(name, TickBoxControllerBuilder::create);
	}

	private <T> Option<T> option(String name, Function<Option<T>, ControllerBuilder<T>> controller) {
		Option<T> option = Option.<T>createBuilder()
				.name(text("option." + name))
				.description(this.description(name, "option." + name + ".description"))
				.binding(read(DEFAULTS, name), () -> read(Weatherbound.config(), name), value -> write(Weatherbound.config(), name, value))
				.controller(controller)
				.build();
		this.options.put(name, option);
		return option;
	}

	private ListOption<String> hiddenOn() {
		String name = "hiddenOn";
		ListOption<String> option = ListOption.<String>createBuilder()
				.name(text("option." + name))
				.description(this.description(name, "option." + name + ".description"))
				.binding(List.of(), () -> read(Weatherbound.config(), name), value -> write(Weatherbound.config(), name, value))
				.controller(StringControllerBuilder::create)
				.initial("")
				.build();
		this.options.put(name, option);
		return option;
	}

	private OptionDescription description(String topic, String text) {
		return OptionDescription.createBuilder().customImage(this.preview.of(topic)).text(text(text)).build();
	}

	private static ConfigCategory.Builder category(String name, Option<?>... options) {
		return ConfigCategory.createBuilder().name(text("category." + name)).options(List.of(options));
	}

	/** Its heading takes the place of the option in the right half too, so it needs something to show there. */
	private OptionGroup group(String name, String topic, Option<?>... options) {
		return OptionGroup.createBuilder().name(text("group." + name)).description(OptionDescription.createBuilder().customImage(this.preview.of(topic)).build())
				.options(List.of(options)).build();
	}

	private static Component text(String key) {
		return Component.translatable(TEXT + key);
	}

	/** The file has colors as plain numbers. */
	@SuppressWarnings("unchecked")
	private static <T> T read(SnowConfig config, String name) {
		try {
			Object value = SnowConfig.field(name).get(config);
			return (T) (name.equals("color") ? new Color((Integer) value) : value);
		} catch (IllegalAccessException exception) {
			throw new IllegalStateException(exception);
		}
	}

	private static void write(SnowConfig config, String name, Object value) {
		try {
			SnowConfig.field(name).set(config, value instanceof Color color ? color.getRGB() & 0xFFFFFF : value instanceof List<?> list ? new ArrayList<>(list) : value);
		} catch (IllegalAccessException exception) {
			throw new IllegalStateException(exception);
		}
	}
}
