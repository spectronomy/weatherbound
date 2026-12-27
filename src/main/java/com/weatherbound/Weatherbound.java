package com.weatherbound;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
//? if <1.21.6
//import net.minecraft.world.level.levelgen.Heightmap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Weatherbound implements ClientModInitializer {
	static final Logger LOGGER = LoggerFactory.getLogger("weatherbound");
	/** The settings screen needs this library. Without it, they can only be changed in the file. */
	static final boolean HAS_SETTINGS_SCREEN = FabricLoader.getInstance().isModLoaded("yet_another_config_lib_v3");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("weatherbound.json");
	private static final float EASE_PER_TICK = 1 / 25.0F;
	private static final float MELT_PER_TICK = 1 / 200.0F;
	private static final float FREEZE_PER_TICK = 1 / 1200.0F;

	private static SnowConfig config = new SnowConfig();
	private static float snowfall;
	private static float cover;
	private static float storm;
	private static float frost;
	private static double snowed;

	@Override
	public void onInitializeClient() {
		load();
		ScreenEvents.AFTER_INIT.register((minecraft, screen, width, height) -> ScreenMouseEvents.beforeMouseClick(screen).register(Snowfall::clicked));
		ClientTickEvents.END_CLIENT_TICK.register(Weatherbound::tick);
	}

	static SnowConfig config() {
		return config;
	}

	static void load() {
		try {
			SnowConfig read = Files.exists(FILE) ? GSON.fromJson(Files.readString(FILE), SnowConfig.class) : null;
			config = read == null ? new SnowConfig() : read;
		} catch (IOException | JsonParseException exception) {
			LOGGER.error("Could not read {}, so the usual settings are used", FILE, exception);
		}

		config.keepWithinBounds();
	}

	static void save() {
		try {
			Files.writeString(FILE, GSON.toJson(config));
		} catch (IOException exception) {
			LOGGER.error("Could not save {}", FILE, exception);
		}

		Snowfall.startOver();
		// The settings may have changed what the drifts look like.
		Snowfall.scene().clear();
	}

	/** How hard it snows on the screen right now, from 0 to 1. */
	static float snowfall() {
		return snowfall;
	}

	/** How much snow has gathered by now, from 0 to 1, so that windows open with snow already on them. */
	static float cover() {
		return cover;
	}

	/** How much of a blizzard it is, from 0 to 1. */
	static float storm() {
		return storm;
	}

	/** How far icicles have grown, from 0 to 1. */
	static float frost() {
		return frost;
	}

	/** How many seconds snow has fallen since the game started, where those in a blizzard count twice. */
	static double snowed() {
		return snowed;
	}

	static void tick(Minecraft minecraft) {
		float target;

		if (minecraft.level != null && minecraft.player != null) {
			Level level = minecraft.level;
			BlockPos eyes = BlockPos.containing(minecraft.player.getEyePosition());
			target = switch (config.when) {
				case ON_ME -> precipitationAt(level, eyes) == Biome.Precipitation.SNOW ? level.getRainLevel(1) : 0;
				case SNOWY_WEATHER -> precipitationIn(level, eyes) == Biome.Precipitation.SNOW ? level.getRainLevel(1) : 0;
				case ALWAYS -> 1;
				case NEVER -> 0;
			};
		} else if (config.when == SnowConfig.When.ALWAYS && config.mainMenu) {
			target = 1;
		} else {
			snowfall = 0;
			cover = 0;
			storm = 0;
			frost = 0;
			return;
		}

		snowed += target > 0 ? (1 + storm) / 20 : 0;
		snowfall = Mth.approach(snowfall, target, EASE_PER_TICK);
		storm = Mth.approach(storm, config.blizzard && minecraft.level != null ? minecraft.level.getThunderLevel(1) : 0, EASE_PER_TICK);
		cover = Math.clamp(cover + (target > 0 ? (1 + storm) / (20 * config.growSeconds) : -MELT_PER_TICK), 0.0F, 1.0F);
		frost = Math.clamp(frost + (target == 0 ? -MELT_PER_TICK : cover == 1 ? FREEZE_PER_TICK * (1 + storm) : 0), 0.0F, 1.0F);
	}

	/** What comes down on a place right now, if it is under the open sky. */
	private static Biome.Precipitation precipitationAt(Level level, BlockPos place) {
		//? if >=1.21.6 {
		return level.precipitationAt(place);
		//?} else {
		/*boolean open = level.isRaining() && level.canSeeSky(place) && level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, place).getY() <= place.getY();
		return open ? precipitationIn(level, place) : Biome.Precipitation.NONE;
		*///?}
	}

	/** What bad weather brings to the biome of a place. */
	private static Biome.Precipitation precipitationIn(Level level, BlockPos place) {
		//~ if >=1.21.2 'place);' -> 'place, level.getSeaLevel());'
		return level.getBiome(place).value().getPrecipitationAt(place, level.getSeaLevel());
	}
}
