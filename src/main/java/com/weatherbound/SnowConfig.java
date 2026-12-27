package com.weatherbound;

import dev.isxander.yacl3.api.NameableEnum;
import dev.isxander.yacl3.config.v2.api.SerialEntry;
import dev.isxander.yacl3.config.v2.api.autogen.IntSlider;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/** Everything on the settings screen, in the order it is shown there. The names are those in the file. */
public class SnowConfig {
	@SerialEntry @IntSlider(min = 0, max = 100, step = 1)
	public int density = 60;
	@SerialEntry @IntSlider(min = 10, max = 300, step = 1)
	public int speed = 100;
	@SerialEntry @IntSlider(min = 50, max = 300, step = 1)
	public int size = 100;
	@SerialEntry @IntSlider(min = 10, max = 100, step = 1)
	public int opacity = 100;
	@SerialEntry @IntSlider(min = 0, max = 300, step = 1)
	public int sway = 100;
	@SerialEntry @IntSlider(min = -100, max = 100, step = 1)
	public int wind = 0;
	@SerialEntry @IntSlider(min = 1, max = 3, step = 1)
	public int layers = 3;
	@SerialEntry
	public int color = 0xFFFFFF;

	@SerialEntry
	public boolean windowPiles = true;
	@SerialEntry
	public boolean buttonPiles = true;
	@SerialEntry @IntSlider(min = 25, max = 200, step = 1)
	public int pileHeight = 100;
	@SerialEntry @IntSlider(min = 5, max = 300, step = 1)
	public int growSeconds = 45;
	@SerialEntry
	public boolean overhang = true;

	@SerialEntry
	public boolean mouse = true;
	@SerialEntry
	public boolean memory = true;
	@SerialEntry
	public boolean itemMoves = true;
	@SerialEntry
	public boolean snowballs = false;
	@SerialEntry
	public boolean tooltips = true;
	@SerialEntry
	public boolean icicles = true;
	@SerialEntry
	public boolean snowman = true;
	@SerialEntry
	public boolean fox = true;
	@SerialEntry
	public boolean warmFurnaces = true;
	@SerialEntry
	public boolean blizzard = true;
	@SerialEntry
	public boolean slides = true;
	@SerialEntry @IntSlider(min = 0, max = 100, step = 1)
	public int volume = 50;

	@SerialEntry
	public When when = When.ON_ME;
	@SerialEntry
	public boolean inventories = true;
	@SerialEntry
	public boolean gameMenus = true;
	@SerialEntry
	public boolean otherMods = true;
	@SerialEntry
	public boolean mainMenu = true;
	@SerialEntry
	public List<String> hiddenOn = new ArrayList<>();

	public enum When implements NameableEnum {
		ON_ME, SNOWY_WEATHER, ALWAYS, NEVER;

		@Override
		public Component getDisplayName() {
			return Component.translatable("weatherbound.when." + this.name().toLowerCase(Locale.ROOT));
		}
	}

	static Field field(String name) {
		try {
			return SnowConfig.class.getField(name);
		} catch (NoSuchFieldException exception) {
			throw new IllegalArgumentException(exception);
		}
	}

	/** The library keeps only its own sliders within bounds, not a file that was edited by hand. */
	void keepWithinBounds() {
		try {
			for (Field field : SnowConfig.class.getFields()) {
				IntSlider bounds = field.getAnnotation(IntSlider.class);

				if (bounds != null) {
					field.setInt(this, Math.clamp(field.getInt(this), bounds.min(), bounds.max()));
				}
			}
		} catch (IllegalAccessException exception) {
			throw new IllegalStateException(exception);
		}

		this.when = this.when == null ? When.ON_ME : this.when;
		this.hiddenOn = this.hiddenOn == null ? new ArrayList<>() : this.hiddenOn;
	}
}
