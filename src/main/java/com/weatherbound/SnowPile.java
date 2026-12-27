package com.weatherbound;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.joml.Vector2f;
import org.jspecify.annotations.Nullable;

/** The snow on top of one window: flakes land on it, heap up into drifts, and it slides, gets knocked off or melts. */
final class SnowPile {
	private static final int SNOW = 0xFFFFFFFF;
	// The two shades along the lower edge of the snow on a grass block.
	private static final int SHADE = 0xFFD7EFEF;
	private static final int DEEP_SHADE = 0xFFB2D5D5;
	private static final int SHADOW = 0x38000000;
	private static final int PUMPKIN = 0xFFE38A1D;

	private static final float SECONDS_TO_GROW_ICE = 40;
	private static final int NO_SNOWMAN = -1;
	private static final int ROOM_FOR_SNOWMAN = 80;
	/** One row of pixels each: s and h are snow and its shade, p, d and g the pumpkin with its face and stalk, and b the arms. */
	private static final String[] SNOWMAN = {
			"     g     ",
			"   ppppp   ",
			"   pdpdp   ",
			"   ppppp   ",
			"   pdddp   ",
			"   sssss   ",
			"b  ssssh  b",
			" bbsssshbb ",
			"   ssssh   ",
			"  ssssssh  ",
			"  ssssssh  ",
			"  ssssshh  ",
			"   hhhhh   "
	};
	private static final int PUMPKIN_ROWS = 5;

	// Three rows of three pixels: the same flakes as in the game's falling snow, and lumps of settled snow.
	private static final int[] FLAKES = {0b000_010_000, 0b000_010_100, 0b010_111_010, 0b101_010_101, 0b010_101_010};
	private static final int[] CRUMBS = {0b011_011_000, 0b110_110_000, 0b010_111_011, 0b110_111_110, 0b111_111_111};

	private static final float GRAIN = 0.5F;
	// At full density, and with drifts that take the usual 45 seconds to grow.
	private static final float GRAINS_PER_FLAKE = 10;
	private static final float FLAKES_PER_COLUMN_PER_SECOND = 0.025F;

	/** The share of a full drift that the pointer leaves behind, or the drifts would never get to grow. */
	private static final float OUT_OF_REACH = 0.4F;
	private static final float SECONDS_TO_MELT = 8;
	private static final float DROPS_PER_COLUMN_PER_SECOND = 0.06F;

	private final SnowScene scene;

	private final Random random = new Random();
	final float[] heights;
	private final float[] limits;
	private final int[] fringe;
	private final List<Flake> flakes = new ArrayList<>();
	private final List<Crumb> crumbs = new ArrayList<>();
	final List<Icicle> icicles = new ArrayList<>();
	/** The column that it stands on. */
	int snowman = NO_SNOWMAN;
	private ScreenRectangle window;
	private final boolean button;
	private float dueFlakes;
	private float dueDrops;
	private float untilSlip;
	/** Whether there was a snowman, which does not come back right away. */
	private boolean toppled;
	@Nullable SnowFox fox;
	private float untilFox;
	/** Whether something burns under the window. */
	boolean warm;

	SnowPile(SnowScene scene, ScreenRectangle window, @Nullable Memory memory) {
		this.scene = scene;
		int width = window.width();
		this.button = window.height() < 40;
		float tallest = (this.button ? 3.9F : 10) * this.scene.config.pileHeight / 100;
		this.window = window;
		this.heights = new float[width];
		this.limits = new float[width];
		this.fringe = new int[width];

		// The same window always gets the same drifts, as if the snow had stayed there while it was closed.
		Random shape = new Random(window.hashCode());
		float longWave = shape.nextFloat(Mth.TWO_PI);
		float shortWave = shape.nextFloat(Mth.TWO_PI);
		float bump = 0;
		int hanging = 1;

		for (int column = 0; column < width; column++) {
			float drift = 0.75F + 0.15F * Mth.sin(column * 0.09F + longWave) + 0.1F * Mth.sin(column * 0.24F + shortWave);
			float corner = Math.max(0, 1 - (Math.min(column, width - 1 - column) + 0.5F) / (tallest * 1.3F));
			bump = shape.nextInt(4) == 0 ? shape.nextFloat() : bump;
			this.limits[column] = Math.max(Math.min(2, tallest * 0.6F), tallest * drift * Mth.sqrt(1 - corner * corner));
			this.heights[column] = Math.min(this.limits[column] * this.scene.cover + bump, this.limits[column]);

			if (column % 2 == 0) {
				hanging = Math.clamp(hanging + shape.nextInt(-1, 2), 1, this.button ? 2 : 4);
			}

			this.fringe[column] = hanging;
		}

		if (this.scene.config.icicles && !this.button) {
			for (int column = shape.nextInt(6, 13); column < width - 7; column += shape.nextInt(6, 17)) {
				// More short ones than long ones.
				float limit = 5 + 13 * (float) Math.pow(shape.nextFloat(), 1.2);
				Icicle.add(this.icicles, shape, column, limit, this.scene.frost);
			}
		}

		// Flakes were already on their way down before the window opened.
		this.untilSlip = 6 + this.random.nextFloat(1, 5);
		// No fox gets to run before anyone can see it.
		this.untilFox = Float.MAX_VALUE;

		for (int step = 0; step < 60; step++) {
			this.advance(0.1F);
		}

		boolean roomy = !this.button && width >= ROOM_FOR_SNOWMAN && this.scene.cover > 0.8F;

		if (memory != null) {
			this.restore(memory);
			this.snowman = roomy ? this.snowman : NO_SNOWMAN;
		}

		if (this.scene.config.snowman && roomy && this.snowman == NO_SNOWMAN && !this.toppled && this.random.nextFloat() < this.scene.snowmanChance) {
			this.snowman = this.random.nextInt(width / 6, width * 5 / 6);
		}

		this.untilFox = this.random.nextFloat() < this.scene.foxChance ? this.random.nextFloat(2, 5) : this.random.nextFloat(40, 90);
	}

	/** What a window looked like when it was closed, and how many seconds of snow had fallen by then. */
	record Memory(float[] heights, float[] icicles, int snowman, boolean toppled, double snowed) {
	}

	Memory remember() {
		float[] lengths = new float[this.icicles.size()];

		for (int index = 0; index < lengths.length; index++) {
			lengths[index] = this.icicles.get(index).length;
		}

		return new Memory(this.heights, lengths, this.snowman, this.toppled, this.scene.snowed);
	}

	/** Goes back to how the window was left, apart from the snow that has fallen since. */
	private void restore(Memory memory) {
		float seconds = (float) (this.scene.snowed - memory.snowed);

		if (seconds >= this.scene.config.growSeconds) {
			return;
		}

		for (int column = 0; column < this.heights.length; column++) {
			this.heights[column] = Math.min(this.heights[column], memory.heights[column] + this.limits[column] * seconds / this.scene.config.growSeconds);
		}

		for (int index = 0; index < Math.min(this.icicles.size(), memory.icicles.length); index++) {
			Icicle icicle = this.icicles.get(index);
			icicle.length = Math.min(icicle.length, memory.icicles[index] + icicle.limit * seconds / SECONDS_TO_GROW_ICE);
		}

		this.snowman = memory.snowman;
		this.toppled = memory.toppled;
	}

	/** Follows its window around the screen, unless this is another window altogether. */
	boolean moveTo(ScreenRectangle window) {
		this.window = window;
		return window.width() == this.heights.length;
	}

	void advance(float seconds) {
		this.dueFlakes += seconds * this.scene.snowfall * (1 + this.scene.storm) * FLAKES_PER_COLUMN_PER_SECOND * this.scene.config.density / 100 * this.heights.length;

		for (; this.dueFlakes >= 1; this.dueFlakes--) {
			this.flakes.add(new Flake(this.random.nextInt(this.heights.length), FLAKES[this.random.nextInt(FLAKES.length)],
					this.random.nextFloat(26, 46), this.random.nextFloat(Mth.TWO_PI)));
		}

		// Fewer flakes bring more snow each, so the drifts grow in the time that was set.
		float grains = GRAINS_PER_FLAKE * 100 / Math.max(this.scene.config.density, 1) * 45 / this.scene.config.growSeconds * this.scene.haste;

		this.flakes.removeIf(flake -> {
			flake.y += flake.speed * this.scene.pace() * seconds;

			if (flake.y < this.window.top() - this.heights[flake.column]) {
				return false;
			}

			for (int grain = 0; grain < grains && !this.warm; grain++) {
				this.land(Math.clamp(flake.column + Math.round(this.random.nextGaussian() * 2.5), 0, this.heights.length - 1));
			}

			return true;
		});

		if (this.warm) {
			this.melt(seconds);
		}

		this.untilSlip -= seconds;

		if (this.untilSlip < 0) {
			int middle = this.heights.length / 2;

			if (this.scene.config.slides && this.scene.snowfall > 0 && this.heights[middle] > this.limits[middle] / 2) {
				this.slip();
			}

			// A thin layer holds on for longer.
			this.untilSlip = this.random.nextFloat(40, 100) / this.limits[middle];
		}

		this.crumbs.removeIf(crumb -> !crumb.advance(seconds));
		this.untilFox -= seconds;

		if (this.fox != null) {
			this.fox = this.fox.advance(seconds) ? this.fox : null;
		} else if (this.untilFox < 0) {
			this.sendFox(this.random.nextBoolean() ? 1 : -1);
			this.untilFox = this.random.nextFloat(40, 90);
		}

		for (Icicle icicle : this.icicles) {
			float grown = icicle.length + icicle.limit * seconds * this.scene.haste / SECONDS_TO_GROW_ICE;
			icicle.length = this.warm ? Math.max(0, icicle.length - icicle.limit * seconds / SECONDS_TO_MELT) : Math.min(grown, icicle.limit * this.scene.frost);
		}
	}

	/** Lets a fox run to the right for 1 and to the left for -1, if there is a drift for it to come out of. */
	void sendFox(int direction) {
		int start = direction > 0 ? SnowFox.ROOM_TO_JUMP / 2 : this.heights.length - SnowFox.ROOM_TO_JUMP / 2;

		if (this.scene.config.fox && !this.button && !this.warm && this.heights.length >= ROOM_FOR_SNOWMAN && this.scene.snowfall > 0.9F
				&& this.heights[start] > this.limits[start] / 2 && !this.pointerIsNear(start, 60)) {
			this.fox = new SnowFox(this, direction);
		}
	}

	boolean pointerIsNear(float column, float distance) {
		return this.scene.pointer != null && this.scene.pointer.distance(this.window.left() + column, this.window.top() - 10) <= distance;
	}

	/** A paw sinks in a little. */
	void print(int column) {
		for (int paw = column; paw < column + 2; paw++) {
			if (paw >= 0 && paw < this.heights.length && this.heights[paw] > 3) {
				this.heights[paw] -= 1.3F;
			}
		}
	}

	/** Snow flies up where the fox goes in or comes out. */
	void burst(int column) {
		for (int bit = 0; bit < 10; bit++) {
			this.scene.loose.add(LooseBit.lump(this.random, this.window.left() + column + this.random.nextInt(-4, 5), this.window.top() - this.height(column) - 1, this.random.nextFloat(-30, 30)));
		}

		for (int near = Math.max(column - 3, 0); near < Math.min(column + 4, this.heights.length); near++) {
			this.heights[near] *= 0.7F;
		}

		this.scene.crunch(0.4F);
	}

	/** Puts down a grain, which first rolls downhill: that keeps the drifts smooth. */
	private void land(int column) {
		for (int step = -1; step <= 1; step += 2) {
			while (column + step >= 0 && column + step < this.heights.length && this.heights[column + step] < this.heights[column] - GRAIN) {
				column += step;
			}
		}

		this.heights[column] = Math.min(this.heights[column] + GRAIN, this.limits[column]);
	}

	private void melt(float seconds) {
		this.dueDrops += seconds * DROPS_PER_COLUMN_PER_SECOND * this.heights.length;

		for (; this.dueDrops >= 1; this.dueDrops--) {
			int column = this.random.nextInt(this.heights.length);

			if (this.height(column) > 0) {
				this.scene.loose.add(LooseBit.drop(this.random, this.window.left() + column, this.window.top() + this.hanging(column)));
			}
		}

		for (int column = 0; column < this.heights.length; column++) {
			this.heights[column] = Math.max(0, this.heights[column] - this.limits[column] * seconds / SECONDS_TO_MELT);
		}
	}

	/** Sweeps off the upper part of the snow wherever the pointer went through it. */
	void brush(Vector2f from, Vector2f to) {
		int left = this.window.left();
		float push = Math.clamp((to.x - from.x) * 6, -90, 90);
		int lumps = 0;

		for (int column = 0; column < this.heights.length; column++) {
			if (crosses(from, to, left + column, this.window.top() - this.heights[column] - 1, this.window.top() + 2)) {
				lumps += this.knockOff(column, this.limits[column] * OUT_OF_REACH, push);
			}
		}

		if (lumps > 0) {
			this.scene.crunch(Math.min(1, 0.25F + lumps / 25.0F));
		}

		for (Icicle icicle : this.icicles) {
			if (icicle.isSeen() && crosses(from, to, left + icicle.column, this.window.bottom(), this.window.bottom() + icicle.length)) {
				this.snap(icicle, push);
			}
		}

		if (this.snowman != NO_SNOWMAN) {
			int ground = this.window.top() - this.snowmanGround();

			for (int side = -4; side <= 4 && this.snowman != NO_SNOWMAN; side += 4) {
				if (crosses(from, to, left + this.snowman + side, ground - SNOWMAN.length, ground - 2)) {
					this.topple(push);
				}
			}
		}
	}

	/** Whether the pointer went through an upright line, give or take two pixels. */
	private static boolean crosses(Vector2f from, Vector2f to, float x, float top, float bottom) {
		if (x < Math.min(from.x, to.x) - 2 || x > Math.max(from.x, to.x) + 2) {
			return false;
		}

		// A pointer that mostly goes up or down can cross the whole line between two frames.
		boolean along = Math.abs(to.x - from.x) > Math.abs(to.y - from.y);
		float y = along ? Mth.lerp(Math.clamp((x - from.x) / (to.x - from.x), 0, 1), from.y, to.y) : 0;
		return (along ? y : Math.max(from.y, to.y)) >= top && (along ? y : Math.min(from.y, to.y)) <= bottom;
	}

	/** Lets go of some snow above an item that was moved. The strength goes from 0 to 1. */
	void jolt(Vector2f pointer, float strength) {
		float reach = 4 + 22 * strength;
		int lumps = 0;

		for (int column = 0; column < this.heights.length; column++) {
			if (Math.abs(this.window.left() + column - pointer.x) <= reach && pointer.y > this.window.top()) {
				lumps += this.knockOff(column, this.limits[column] * OUT_OF_REACH, 0);
			}
		}

		if (lumps > 0) {
			this.scene.crunch(0.2F + 0.4F * strength);
		}

		if (this.fox != null && this.fox.isNear(pointer.x - this.window.left(), reach) && pointer.y > this.window.top()) {
			this.fox.scare();
		}

		if (this.snowman != NO_SNOWMAN && Math.abs(this.window.left() + this.snowman - pointer.x) <= reach && pointer.y > this.window.top()) {
			this.topple(0);
		}
	}

	/** Knocks off everything near the place where a snowball hit. */
	void hit(Vector2f target, float reach) {
		if (this.fox != null && this.fox.isNear(target.x - this.window.left(), 2 * reach) && Math.abs(target.y - this.window.top()) < 2 * reach) {
			this.fox.scare();
		}

		for (int column = 0; column < this.heights.length; column++) {
			float distance = this.window.left() + column - target.x;

			if (Math.abs(distance) <= reach && target.y > this.window.top() - this.heights[column] - reach && target.y < this.window.top() + reach) {
				this.knockOff(column, 0, distance * 4);
			}
		}

		for (Icicle icicle : this.icicles) {
			float distance = this.window.left() + icicle.column - target.x;

			if (icicle.isSeen() && Math.abs(distance) <= reach && target.y > this.window.bottom() - reach && target.y < this.window.bottom() + icicle.length + reach) {
				this.snap(icicle, distance * 4);
			}
		}

		if (this.snowman != NO_SNOWMAN && target.distance(this.window.left() + this.snowman, this.window.top() - this.snowmanGround() - SNOWMAN.length / 2.0F) <= reach) {
			this.topple(0);
		}
	}

	/** Lays down a share of the full drift, whatever has fallen so far. */
	void settle(float share) {
		for (int column = 0; column < this.heights.length; column++) {
			this.heights[column] = this.limits[column] * Math.clamp(share, 0, 1);
		}
	}

	private void snap(Icicle icicle, float push) {
		int length = Math.round(icicle.length);

		for (int y = 0; y < length; y++) {
			for (int x = icicle.left(y, length); x < icicle.right(y, length); x += 2) {
				this.scene.loose.add(LooseBit.shard(this.random, this.window.left() + icicle.column + x, this.window.bottom() + y, push, icicle.color(x, y, length)));
			}
		}

		icicle.length = 0;
		this.scene.tinkle();
	}

	private void topple(float push) {
		int left = this.window.left() + this.snowman;
		int top = this.window.top() - this.snowmanGround() - SNOWMAN.length;
		this.snowman = NO_SNOWMAN;
		this.toppled = true;

		for (int bit = 0; bit < 20; bit++) {
			this.scene.loose.add(LooseBit.lump(this.random, left + this.random.nextInt(-3, 4), top + this.random.nextInt(PUMPKIN_ROWS, SNOWMAN.length), push));
			this.scene.loose.add(LooseBit.shard(this.random, left + this.random.nextInt(-2, 3), top + this.random.nextInt(PUMPKIN_ROWS), push, PUMPKIN));
		}

		this.scene.crunch(1);
	}

	/** Shakes everything off a button that was pressed. */
	void shakeOff(ScreenRectangle pressed) {
		if (!this.button || !this.window.overlaps(pressed)) {
			return;
		}

		int lumps = 0;

		for (int column = 0; column < this.heights.length; column++) {
			lumps += this.knockOff(column, 0, 0);
		}

		if (lumps > 0) {
			this.scene.crunch(1);
		}
	}

	/** Returns how many lumps came off. */
	private int knockOff(int column, float kept, float push) {
		int lumps = 0;

		// Too little to see would only make a noise.
		if (this.heights[column] < kept + 2 * GRAIN) {
			return lumps;
		}

		for (float height = kept + this.random.nextFloat(3); height < this.heights[column]; height += this.random.nextFloat(2, 4)) {
			this.scene.loose.add(LooseBit.lump(this.random, this.window.left() + column, this.window.top() - height, push));
			lumps++;
		}

		this.heights[column] = kept;
		return lumps;
	}

	/** Lets the snow at one end slide off the window. */
	void slip() {
		this.scene.crunch(this.button ? 0.15F : 0.5F);
		boolean left = this.random.nextBoolean();
		int length = Math.min(this.random.nextInt(8, 30), this.heights.length / 3);

		for (int distance = 0; distance < length; distance++) {
			int column = left ? distance : this.heights.length - 1 - distance;
			float kept = this.heights[column] * distance / length;

			for (float height = kept; height < this.heights[column]; height += this.random.nextFloat(1, 3)) {
				this.crumbs.add(new Crumb(this.window, left ? -1 : 1, this.random, this.window.left() + column, this.window.top() - height));
			}

			this.heights[column] = kept;
		}
	}

	void extractFalling(SnowPixels pixels) {
		int flakeColor = Drawing.withAlpha(this.scene.snowfall * this.scene.config.opacity / 100, -1);
		float size = this.scene.config.size / 100.0F;

		for (Flake flake : this.flakes) {
			float above = this.window.top() - this.heights[flake.column] - flake.y;
			float sway = Mth.sin(flake.y * 0.06F + flake.phase) * Math.min(6, above * 0.2F) * this.scene.config.sway / 100;
			float blown = above * this.scene.slant();
			extractShape(pixels, flake.shape, this.window.left() + flake.column + sway - blown, flake.y, size, flakeColor, flakeColor);
		}

		for (Crumb crumb : this.crumbs) {
			extractShape(pixels, crumb.shape, crumb.x, crumb.y, 1, SNOW, SHADE);
		}
	}

	static void extractShape(SnowPixels pixels, int shape, float x, float y, float size, int color, int undersideColor) {
		for (int pixel = 0; pixel < 9; pixel++) {
			if ((shape >> pixel & 1) == 1) {
				pixels.add(x + (pixel % 3 - 1) * size, y + (pixel / 3 - 1) * size, size, size, pixel < 6 ? color : undersideColor);
			}
		}
	}

	static int lump(Random random) {
		return random.nextInt(3) == 0 ? 0b000_010_000 : CRUMBS[random.nextInt(CRUMBS.length)];
	}

	void extract(SnowPixels pixels) {
		if (this.snowman != NO_SNOWMAN) {
			this.extractSnowman(pixels);
		}

		if (this.fox != null) {
			this.fox.extract(pixels, this.window.left(), this.window.top());
		}

		for (int column = 0; column < this.heights.length; column++) {
			int height = this.height(column);

			if (height == 0) {
				continue;
			}

			int hanging = this.hanging(column);
			int x = this.window.left() + column;
			int surface = this.window.top() - height;
			int bottom = this.window.top() + hanging;
			int shaded = Math.max(surface, bottom - 1 - (height + hanging) / 4);
			pixels.add(x, surface, 1, bottom - surface, SNOW);
			pixels.add(x, shaded, 1, bottom - shaded, SHADE);

			if (height + hanging > 3) {
				pixels.add(x, bottom - 1, 1, 1, DEEP_SHADE);
			}

			if (hanging > 0) {
				pixels.add(x, bottom, 1, 1, SHADOW);
			}

			if (this.height(column + 1) < height) {
				// Light comes from the upper left, as it does for the game's own windows.
				pixels.add(x, surface, 1, height - this.height(column + 1), SHADE);
			}
		}
	}

	void extractIcicles(SnowPixels pixels) {
		this.icicles.forEach(icicle -> this.extractIcicle(pixels, icicle));
	}

	private void extractIcicle(SnowPixels pixels, Icicle icicle) {
		int length = Math.round(icicle.length * this.scene.snowfall);

		for (int y = 0; length >= 2 && y < length; y++) {
			for (int x = icicle.left(y, length); x < icicle.right(y, length); x++) {
				pixels.addUntinted(this.window.left() + icicle.column + x, this.window.bottom() + y, 1, 1, icicle.color(x, y, length));
			}
		}
	}

	/** The highest snow under it, so that it stands on the drift instead of in it. */
	private int snowmanGround() {
		return Math.max(this.height(this.snowman), Math.max(this.height(this.snowman - 3), this.height(this.snowman + 3)));
	}

	private void extractSnowman(SnowPixels pixels) {
		int ground = this.snowmanGround();

		// It is gone with the snow that it stands on.
		if (ground < 2) {
			return;
		}

		for (int row = 0; row < SNOWMAN.length; row++) {
			for (int column = 0; column < SNOWMAN[row].length(); column++) {
				int x = this.window.left() + this.snowman - SNOWMAN[row].length() / 2 + column;
				int y = this.window.top() - ground - SNOWMAN.length + 1 + row;

				switch (SNOWMAN[row].charAt(column)) {
					case 's' -> pixels.add(x, y, 1, 1, SNOW);
					case 'h' -> pixels.add(x, y, 1, 1, DEEP_SHADE);
					case 'p' -> pixels.addUntinted(x, y, 1, 1, PUMPKIN);
					case 'd' -> pixels.addUntinted(x, y, 1, 1, 0xFF4A2A08);
					case 'g' -> pixels.addUntinted(x, y, 1, 1, 0xFF4F7A28);
					case 'b' -> pixels.addUntinted(x, y, 1, 1, 0xFF6B4A2B);
					default -> {
					}
				}
			}
		}
	}

	private int hanging(int column) {
		return this.scene.config.overhang ? Math.min(this.fringe[column], this.height(column) * 2 / 3) : 0;
	}

	/** Shrinks along with the snowfall, so the snow melts away when it stops. */
	int height(int column) {
		return column < 0 || column >= this.heights.length ? 0 : (int) (this.heights[column] * this.scene.snowfall);
	}

	private static final class Flake {
		private final int column;
		private final int shape;
		private final float speed;
		private final float phase;
		private float y = -3;

		private Flake(int column, int shape, float speed, float phase) {
			this.column = column;
			this.shape = shape;
			this.speed = speed;
			this.phase = phase;
		}
	}

	/** A lump, or a speck of powder that the air holds up, on its way off the end of the window. */
	private static final class Crumb {
		private static final float SLIDE = 260;
		private static final float GRAVITY = 320;

		private final ScreenRectangle window;
		private final int direction;
		private final int shape;
		private final float drift;
		private final float fastestFall;
		private float x;
		private float y;
		private float velocityX;
		private float velocityY;
		private float life;

		private Crumb(ScreenRectangle window, int direction, Random random, float x, float y) {
			boolean powder = random.nextInt(3) == 0;
			this.window = window;
			this.direction = direction;
			this.shape = powder ? 0b000_010_000 : CRUMBS[random.nextInt(CRUMBS.length)];
			this.drift = powder ? random.nextFloat(4, 34) : random.nextFloat(3, 20);
			this.fastestFall = powder ? random.nextFloat(30, 110) : random.nextFloat(180, 320);
			this.life = random.nextFloat(1.1F, 1.9F);
			this.x = x;
			this.y = y;
		}

		/** Returns whether it is still there. */
		private boolean advance(float seconds) {
			if (this.x > this.window.left() - 2 && this.x < this.window.right() + 2) {
				this.velocityX += this.direction * SLIDE * seconds;
			} else {
				this.velocityX = this.direction * this.drift;
				this.velocityY = Math.min(this.velocityY + GRAVITY * seconds, this.fastestFall);
				this.life -= seconds;
			}

			this.x += this.velocityX * seconds;
			this.y += this.velocityY * seconds;
			return this.life > 0;
		}
	}
}
