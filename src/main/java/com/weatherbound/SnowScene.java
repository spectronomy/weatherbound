package com.weatherbound;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import org.joml.Vector2f;
import org.jspecify.annotations.Nullable;

/** One stretch of snowy weather with its drifts: the one on the open screen, or a small one in the settings' preview. */
final class SnowScene {
	private static final int STRIP_WIDTH = 64;
	private static final int STRIP_HEIGHT = 256;
	private static final int MOST_SNOWBALLS = 8;
	private static final float SNOWBALL_REACH = 18;
	private static final long MILLIS_BETWEEN_SOUNDS = 90;
	private static final Holder<SoundEvent> CRUNCH = Holder.direct(SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace("block.snow.step")));
	private static final Holder<SoundEvent> TINKLE = Holder.direct(SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace("block.glass.break")));

	private static final Map<Holder<SoundEvent>, Long> LAST_PLAYED = new HashMap<>();

	final List<SnowPile> piles = new ArrayList<>();
	/** Apart from the drifts, because a button that sheds its snow often opens another screen. */
	final List<LooseBit> loose = new ArrayList<>();
	final List<Snowball> snowballs = new ArrayList<>();
	private final Random random = new Random();
	private final Identifier texture;
	private final boolean audible;
	SnowConfig config;
	/** How hard it snows, how much has gathered by now and how much of a blizzard it is, all from 0 to 1. */
	float snowfall;
	float cover;
	float storm;
	/** How far icicles have grown, which only begins once the drifts are full. */
	float frost;
	/** How likely a snowman is to stand on a wide window when it opens. */
	float snowmanChance = 1 / 6.0F;
	/** How likely a fox is to show up soon after a wide window opens. */
	float foxChance = 1 / 5.0F;
	/** Where the pointer is, unless the snow does not mind it. */
	@Nullable Vector2f pointer;
	/** How many seconds snow has fallen, also while no screen was open. */
	double snowed;
	/** The screen that the drifts are on, and what other screens looked like when they were last closed. */
	private String place = "";
	private final Map<String, SnowPile.Memory> memories = new HashMap<>();
	/** How many times faster than usual the drifts grow. */
	float haste = 1;
	private int textureDensity = -1;
	private double time;
	/** How long snow has fallen and how far the wind has blown it, counted up so that neither jumps when the weather turns. */
	private double fallTime;
	private double windTime;

	SnowScene(String texture, SnowConfig config, boolean audible) {
		this.texture = Identifier.fromNamespaceAndPath("weatherbound", texture);
		this.config = config;
		this.audible = audible;
	}

	/** How fast snow falls, where 1 is the usual pace. */
	float pace() {
		return this.config.speed / 100.0F * (1 + 0.6F * this.storm);
	}

	/** How far the wind carries a flake sideways for each pixel that it falls. A blizzard blows the way the wind is set. */
	float slant() {
		float wind = this.config.wind / 100.0F * 1.5F;
		return Math.clamp(wind + Math.copySign(0.8F * this.storm, wind), -2, 2);
	}

	void advance(float seconds) {
		this.time += seconds;
		this.fallTime += seconds * this.pace();
		this.windTime += seconds * this.pace() * this.slant();
		this.piles.forEach(pile -> pile.advance(seconds));
		this.loose.removeIf(bit -> !bit.advance(seconds));
		this.snowballs.removeIf(snowball -> {
			boolean flying = snowball.advance(seconds);

			if (!flying) {
				this.splash(snowball.target);
			}

			return !flying;
		});
	}

	void extractFalling(GuiGraphicsExtractor graphics, ScreenRectangle area) {
		if (this.textureDensity != this.config.density) {
			this.textureDensity = this.config.density;
			Minecraft.getInstance().getTextureManager().registerProvider(this.texture, new ThinnedSnow(this.textureDensity));
		}

		float opacity = this.snowfall * this.config.opacity / 100;
		this.extractLayers(graphics, area, 0, opacity);

		if (this.storm > 0) {
			this.extractLayers(graphics, area, 0.5F, opacity * this.storm);
		}

		SnowPixels pixels = SnowPixels.on(graphics, this.config.color);
		this.piles.forEach(pile -> pile.extractFalling(pixels));
		pixels.submit(graphics);
	}

	/** Meant for behind the windows, so that they never cover a button below one. */
	void extractIcicles(GuiGraphicsExtractor graphics) {
		SnowPixels pixels = SnowPixels.on(graphics, this.config.color);
		this.piles.forEach(pile -> pile.extractIcicles(pixels));
		pixels.submit(graphics);
	}

	void extractSettled(GuiGraphicsExtractor graphics) {
		SnowPixels pixels = SnowPixels.on(graphics, this.config.color);
		this.piles.forEach(pile -> pile.extract(pixels));
		this.loose.forEach(bit -> bit.extract(pixels));
		pixels.submit(graphics);
		this.snowballs.forEach(snowball -> snowball.extract(graphics));
	}

	void matchPiles(String place, List<ScreenRectangle> windows) {
		// One screen can follow right after another.
		if (!place.equals(this.place)) {
			this.remember();
			this.piles.clear();
			this.place = place;
		}

		this.matchPiles(windows);
	}

	void matchPiles(List<ScreenRectangle> windows) {
		while (this.piles.size() > windows.size()) {
			this.piles.removeLast();
		}

		for (int index = 0; index < windows.size(); index++) {
			if (index == this.piles.size()) {
				this.piles.add(this.pile(index, windows.get(index)));
			} else if (!this.piles.get(index).moveTo(windows.get(index))) {
				this.piles.set(index, this.pile(index, windows.get(index)));
			}
		}
	}

	private SnowPile pile(int index, ScreenRectangle window) {
		return new SnowPile(this, window, this.memories.get(this.key(index, window.width())));
	}

	private String key(int index, int width) {
		return this.place + "/" + index + "/" + width;
	}

	private void remember() {
		this.memories.values().removeIf(memory -> this.snowed - memory.snowed() >= this.config.growSeconds);

		for (int index = 0; index < this.piles.size() && this.config.memory; index++) {
			SnowPile pile = this.piles.get(index);
			this.memories.put(this.key(index, pile.heights.length), pile.remember());
		}
	}

	/** Clears the screen, but not without a note of what it looked like. */
	void close() {
		this.remember();
		this.snowballs.clear();
		this.piles.clear();
		this.loose.clear();
	}

	void brush(Vector2f from, Vector2f to) {
		this.piles.forEach(pile -> pile.brush(from, to));
	}

	void shakeOff(ScreenRectangle button) {
		this.piles.forEach(pile -> pile.shakeOff(button));
	}

	/** Snow comes loose above an item that was picked up or put down. */
	void jolt(Vector2f pointer, int items) {
		this.piles.forEach(pile -> pile.jolt(pointer, Math.min(items / 64.0F, 1)));
	}

	void throwSnowball(Vector2f target, int bottom) {
		if (this.snowballs.size() < MOST_SNOWBALLS) {
			this.snowballs.add(new Snowball(new Vector2f(target.x + this.random.nextFloat(-80, 80), bottom), target));
		}
	}

	private void splash(Vector2f target) {
		for (int bit = 0; bit < 30; bit++) {
			float angle = this.random.nextFloat(Mth.TWO_PI);
			float distance = Mth.sqrt(this.random.nextFloat()) * 8;
			float x = target.x + Mth.cos(angle) * distance;
			float y = target.y + Mth.sin(angle) * distance;
			this.loose.add(bit % 3 == 0 ? LooseBit.lump(this.random, x, y, Mth.cos(angle) * 50) : LooseBit.stuck(this.random, x, y));
		}

		this.piles.forEach(pile -> pile.hit(target, SNOWBALL_REACH));
		this.crunch(1);
	}

	void clear() {
		this.close();
		this.memories.clear();
	}

	void crunch(float loudness) {
		if (this.audible) {
			crunch(loudness, this.config.volume);
		}
	}

	static void crunch(float loudness, int volume) {
		play(CRUNCH, 0.9F, loudness, volume);
	}

	void tinkle() {
		if (this.audible) {
			play(TINKLE, 1.6F, 0.35F, this.config.volume);
		}
	}

	private static void play(Holder<SoundEvent> sound, float lowestPitch, float loudness, int volume) {
		long now = Util.getMillis();

		if (volume > 0 && now - LAST_PLAYED.getOrDefault(sound, 0L) > MILLIS_BETWEEN_SOUNDS) {
			LAST_PLAYED.put(sound, now);
			float pitch = lowestPitch + (float) Math.random() * 0.4F;
			Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, loudness * volume / 100));
		}
	}

	private void extractLayers(GuiGraphicsExtractor graphics, ScreenRectangle area, float shift, float opacity) {
		int layers = Math.min(this.config.layers, 3 - Minecraft.getInstance().options.particles().get().ordinal());
		this.extractLayer(graphics, area, 1, 20, 5, shift, opacity * 0.6F);

		if (layers > 1) {
			this.extractLayer(graphics, area, 1, 32, 7, shift, opacity * 0.85F);
		}

		if (layers > 2) {
			this.extractLayer(graphics, area, 2, 24, 4, shift, opacity);
		}
	}

	/** The game's own falling snow, hung in strips that each come down at their own pace. */
	private void extractLayer(GuiGraphicsExtractor graphics, ScreenRectangle area, int nearness, float speed, float sway, float shift, float opacity) {
		float scale = nearness * this.config.size / 100.0F;
		double fallen = this.fallTime * speed;
		double blown = this.windTime * speed + shift * STRIP_WIDTH;
		int width = Mth.ceil(area.width() / scale);
		int height = Mth.ceil(area.height() / scale);
		graphics.pose().pushMatrix();
		graphics.pose().translate(area.left(), area.top());
		graphics.pose().scale(scale, scale);

		// One strip more than fits on either side, to make up for the sway.
		for (int strip = Mth.floor(-blown / STRIP_WIDTH) - 1; strip * STRIP_WIDTH + blown < width + STRIP_WIDTH; strip++) {
			float shuffle = Mth.frac(strip * 0.618F + speed * 0.37F + shift);
			float v = (float) ((shuffle * STRIP_HEIGHT - fallen * (0.85F + 0.3F * Mth.frac(shuffle * 7))) % STRIP_HEIGHT);
			boolean mirrored = (strip & 1) == 0;
			graphics.pose().pushMatrix();
			graphics.pose().translate((float) (strip * STRIP_WIDTH + blown) + Mth.sin((float) this.time * 0.6F + strip * 2) * sway * this.config.sway / 100, 0);
			graphics.blit(GuiPipeline.TEXTURED, this.texture, 0, 0, mirrored ? STRIP_WIDTH : 0, v, STRIP_WIDTH, height,
					mirrored ? -STRIP_WIDTH : STRIP_WIDTH, height, STRIP_WIDTH, STRIP_HEIGHT, ARGB.color(opacity, this.config.color));
			graphics.pose().popMatrix();
		}

		graphics.pose().popMatrix();
	}
}
