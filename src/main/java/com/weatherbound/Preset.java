package com.weatherbound;

import java.util.Locale;
import java.util.Map;

/** Ready-made settings for the sliders that make up the look of the snow. The middle one is what the mod comes with. */
enum Preset {
	LIGHT(30, 80, 130, 0, 2, 60, 90),
	SNOWFALL(60, 100, 100, 0, 3, 100, 45),
	BLIZZARD(100, 170, 60, 50, 3, 150, 20);

	final Map<String, Integer> values;

	Preset(int density, int speed, int sway, int wind, int layers, int pileHeight, int growSeconds) {
		this.values = Map.of("density", density, "speed", speed, "sway", sway, "wind", wind, "layers", layers, "pileHeight", pileHeight, "growSeconds", growSeconds);
	}

	/** Its part of the names of the texts, and the topic of its preview. */
	String key() {
		return this.name().toLowerCase(Locale.ROOT);
	}
}
