package com.weatherbound;

import java.util.Random;
import net.minecraft.util.ARGB;

/** A lump of snow that was knocked off a drift, or a drop of water from a melting one, falling in front of the windows. */
final class LooseBit {
	private static final float FADE_SECONDS = 0.3F;
	private static final int SNOW = 0xFFFFFFFF;
	private static final int UNDERSIDE = 0xFFD7EFEF;
	private static final int WATER = 0xFF6FA8E8;
	private static final int WATER_GLINT = 0xFFC4DFFF;

	private final boolean water;
	/** For bits of something other than snow. */
	private final int color;
	private final int shape;
	private final float gravity;
	private float x;
	private float y;
	private float velocityX;
	private float velocityY;
	private float life;

	private LooseBit(boolean water, int color, int shape, float gravity, float x, float y, float velocityX, float velocityY, float life) {
		this.water = water;
		this.color = color;
		this.shape = shape;
		this.gravity = gravity;
		this.x = x;
		this.y = y;
		this.velocityX = velocityX;
		this.velocityY = velocityY;
		this.life = life;
	}

	/** Flung up a little and along with whatever hit the snow. */
	static LooseBit lump(Random random, float x, float y, float push) {
		return new LooseBit(false, 0, SnowPile.lump(random), 320, x, y, push + random.nextFloat(-22, 22), random.nextFloat(-75, -15), random.nextFloat(0.5F, 1));
	}

	static LooseBit drop(Random random, float x, float y) {
		return new LooseBit(true, 0, 0, 160, x, y, 0, 0, random.nextFloat(0.7F, 1.1F));
	}

	/** A single pixel of ice or pumpkin. */
	static LooseBit shard(Random random, float x, float y, float push, int color) {
		return new LooseBit(false, color, 0b000_010_000, 320, x, y, push + random.nextFloat(-30, 30), random.nextFloat(-50, 10), random.nextFloat(0.5F, 1));
	}

	/** Snow that sticks to the screen where a snowball hit it. */
	static LooseBit stuck(Random random, float x, float y) {
		return new LooseBit(false, 0, SnowPile.lump(random), 0, x, y, 0, 0, random.nextFloat(0.8F, 2));
	}

	/** Returns whether it is still there. */
	boolean advance(float seconds) {
		this.velocityY += this.gravity * seconds;
		this.x += this.velocityX * seconds;
		this.y += this.velocityY * seconds;
		this.life -= seconds;
		return this.life > 0;
	}

	void extract(SnowPixels pixels) {
		int fade = Drawing.withAlpha(Math.min(1, this.life / FADE_SECONDS), -1);

		if (this.water) {
			pixels.addUntinted(this.x, this.y, 1, 1, ARGB.multiply(WATER_GLINT, fade));
			pixels.addUntinted(this.x, this.y + 1, 1, 1, ARGB.multiply(WATER, fade));
		} else if (this.color != 0) {
			pixels.addUntinted(this.x, this.y, 1, 1, ARGB.multiply(this.color, fade));
		} else {
			SnowPile.extractShape(pixels, this.shape, this.x, this.y, 1, ARGB.multiply(SNOW, fade), ARGB.multiply(UNDERSIDE, fade));
		}
	}
}
