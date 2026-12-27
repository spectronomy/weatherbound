package com.weatherbound;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/** Everything on the settings screen, in the order it is shown there. The names are those in the file. */
public class SnowConfig {
	@Bounds(min = 0, max = 100)
	public int density = 60;
	@Bounds(min = 10, max = 300)
	public int speed = 100;
	@Bounds(min = 50, max = 300)
	public int size = 100;
	@Bounds(min = 10, max = 100)
	public int opacity = 100;
	@Bounds(min = 0, max = 300)
	public int sway = 100;
	@Bounds(min = -100, max = 100)
	public int wind = 0;
	@Bounds(min = 1, max = 3)
	public int layers = 3;
	public int color = 0xFFFFFF;

	public boolean windowPiles = true;
	public boolean buttonPiles = true;
	@Bounds(min = 25, max = 200)
	public int pileHeight = 100;
	@Bounds(min = 5, max = 300)
	public int growSeconds = 45;
	public boolean overhang = true;

	public boolean mouse = true;
	public boolean memory = true;
	public boolean itemMoves = true;
	public boolean snowballs = false;
	public boolean tooltips = true;
	public boolean icicles = true;
	public boolean snowman = true;
	public boolean fox = true;
	public boolean warmFurnaces = true;
	public boolean blizzard = true;
	public boolean slides = true;
	@Bounds(min = 0, max = 100)
	public int volume = 50;

	public When when = When.ON_ME;
	public boolean inventories = true;
	public boolean gameMenus = true;
	public boolean otherMods = true;
	public boolean mainMenu = true;
	public List<String> hiddenOn = new ArrayList<>();

	public enum When {
		ON_ME, SNOWY_WEATHER, ALWAYS, NEVER
	}

	@Retention(RetentionPolicy.RUNTIME)
	@interface Bounds {
		int min();

		int max();
	}

	static Field field(String name) {
		try {
			return SnowConfig.class.getField(name);
		} catch (NoSuchFieldException exception) {
			throw new IllegalArgumentException(exception);
		}
	}

	/** The file can be edited by hand. */
	void keepWithinBounds() {
		try {
			for (Field field : SnowConfig.class.getFields()) {
				Bounds bounds = field.getAnnotation(Bounds.class);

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
