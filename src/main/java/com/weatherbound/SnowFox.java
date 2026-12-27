package com.weatherbound;

import net.minecraft.util.Mth;

/** A tiny snow fox: it jumps out of a drift, runs along it, and dives back in at the other end or when the pointer comes near. */
final class SnowFox {
	/** One row of pixels each, facing right: w, s and h are fur and its shades, g the ears, and k the eye and the nose. */
	private static final String[] BODY = {
			"           g   g ",
			"           ws ws ",
			"  www      wwwww ",
			" wwwwws wwwwwkwwk",
			" swwwwswwwwwwwwws",
			"  sswwswwwwwwss  ",
			"     hsssssssh   "
	};
	private static final String[][] LEGS = {{"     h s   h s   ", "    h  s    h s  "}, {"       hs  hs    ", "       hs  hs    "}};
	private static final int MIDDLE_X = 8;
	private static final int MIDDLE_Y = 4;

	private static final float SPEED = 38;
	private static final float SECONDS_PER_STEP = 0.11F;
	private static final float SECONDS_PER_JUMP = 0.6F;
	private static final float JUMP_LENGTH = 16;
	/** The parts of a jump at which it points straight down, and at which it goes into the snow. */
	private static final float HEAD_DOWN = 0.42F;
	private static final float IN_THE_SNOW = 0.6F;
	/** How long it stands and listens before it dives. */
	private static final float SECONDS_TO_LISTEN = 0.6F;
	static final int ROOM_TO_JUMP = 28;
	private static final float SHY_OF_POINTER = 30;

	private enum Doing {
		COMING_OUT, RUNNING, LISTENING, DIVING
	}

	private final SnowPile pile;
	private final int direction;
	private Doing doing = Doing.COMING_OUT;
	private float since;
	/** The column that its middle is over. */
	float column;
	private float ground;
	private int steps;

	SnowFox(SnowPile pile, int direction) {
		this.pile = pile;
		this.direction = direction;
		this.column = direction > 0 ? MIDDLE_X + 2 : pile.heights.length - MIDDLE_X - 2;
		this.ground = this.groundBelow();
	}

	void scare() {
		if (this.doing == Doing.RUNNING || this.doing == Doing.LISTENING) {
			this.start(Doing.DIVING);
		}
	}

	boolean isNear(float column, float distance) {
		return Math.abs(column - this.column) <= distance;
	}

	/** Returns whether it is still there. */
	boolean advance(float seconds) {
		float before = this.since;
		this.since += seconds;
		this.ground = Mth.approach(this.ground, this.groundBelow(), seconds * 40);

		if (this.pile.pointerIsNear(this.column, SHY_OF_POINTER)) {
			this.scare();
		}

		switch (this.doing) {
			case COMING_OUT, DIVING -> {
				this.column += this.direction * JUMP_LENGTH * seconds / SECONDS_PER_JUMP;
				float surface = SECONDS_PER_JUMP * (this.doing == Doing.DIVING ? IN_THE_SNOW : 1 - IN_THE_SNOW);

				if (before < surface && this.since >= surface) {
					this.pile.burst(Math.round(this.column));
				}

				if (this.since >= SECONDS_PER_JUMP) {
					if (this.doing == Doing.DIVING) {
						return false;
					}

					this.start(Doing.RUNNING);
				}
			}
			case RUNNING -> {
				this.column += this.direction * SPEED * seconds;

				if (this.since > (this.steps + 1) * SECONDS_PER_STEP) {
					this.steps++;
					this.pile.print(Math.round(this.column) - this.direction * 4);
				}

				float ahead = this.direction > 0 ? this.pile.heights.length - this.column : this.column;

				if (ahead < ROOM_TO_JUMP) {
					this.start(Doing.LISTENING);
				}
			}
			case LISTENING -> {
				if (this.since >= SECONDS_TO_LISTEN) {
					this.start(Doing.DIVING);
				}
			}
		}

		return true;
	}

	private void start(Doing next) {
		this.doing = next;
		this.since = 0;
	}

	/** The highest snow under its feet. */
	private int groundBelow() {
		int middle = Math.round(this.column);
		return Math.max(this.pile.height(middle), Math.max(this.pile.height(middle - 4), this.pile.height(middle + 4)));
	}

	/** Meant for behind the snow, which hides the part of it that is still in there. */
	void extract(SnowPixels pixels, int windowLeft, int windowTop) {
		// Coming out is the same jump as diving in, backwards.
		float jump = switch (this.doing) {
			case COMING_OUT -> 1 - this.since / SECONDS_PER_JUMP;
			case DIVING -> this.since / SECONDS_PER_JUMP;
			default -> 0;
		};
		boolean upright = jump > HEAD_DOWN;
		int nose = this.doing == Doing.DIVING ? 1 : -1;
		int middleX = windowLeft + Math.round(this.column);
		int middleY = windowTop - Math.round(this.ground + 40 * jump - 66 * jump * jump) - MIDDLE_Y - 1;
		String[] legs = LEGS[this.doing == Doing.RUNNING ? this.steps % 2 : this.doing == Doing.LISTENING ? 1 : 0];

		for (int row = 0; row < BODY.length + legs.length; row++) {
			String line = row < BODY.length ? BODY[row] : legs[row - BODY.length];

			for (int column = 0; column < line.length(); column++) {
				int color = switch (line.charAt(column)) {
					case 'w' -> 0xFFF6FAFC;
					case 's' -> 0xFFCBD8E2;
					case 'h' -> 0xFF9DB0C0;
					case 'g' -> 0xFF6E7B88;
					case 'k' -> 0xFF22242C;
					default -> 0;
				};
				int ahead = column - MIDDLE_X;
				int down = row - MIDDLE_Y;
				int x = middleX + this.direction * (upright ? -nose * down : ahead);
				int y = middleY + (upright ? nose * ahead : down);

				if (color != 0 && y < windowTop) {
					pixels.addUntinted(x, y, 1, 1, color);
				}
			}
		}
	}
}
