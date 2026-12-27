package com.weatherbound;

import java.util.List;
import java.util.Random;
import org.jspecify.annotations.Nullable;

/** Ice that hangs from the bottom of a window. No two neighbors have the same form. */
final class Icicle {
	/** From the lightest to the darkest. */
	static final int[] COLORS = {0xFFFFFFFF, 0xFAD3E8FF, 0xF0A3C6FB, 0xF07BA3EA, 0xF85479C4};

	private enum Form {
		NEEDLE, CONE, BROKEN, DROP, KNOTTED
	}

	final int column;
	final float limit;
	float length;
	private final Form form;
	/** Where the tip is under the root: 0 is its left edge and 1 its right one. */
	private final float side;
	private final int ledgeLeft;
	private final int ledgeRight;
	/** Water that runs down and freezes leaves rings, this many pixels apart. */
	private final int rings;
	private final int firstRing;
	/** Clear ice is darker inside, with a long glint. */
	private final boolean clear;

	private Icicle(Random shape, int column, float limit, float grown, Form form, boolean ledge) {
		this.column = column;
		this.limit = form == Form.BROKEN ? limit * 0.75F : limit;
		this.length = this.limit * grown;
		this.form = form;
		this.side = shape.nextFloat();
		int ledges = !ledge ? 1 : limit > 9 ? 3 : 2;
		this.ledgeLeft = shape.nextInt(ledges);
		this.ledgeRight = shape.nextInt(ledges);
		this.rings = shape.nextInt(3, 6);
		this.firstRing = shape.nextInt(this.rings);
		this.clear = shape.nextInt(3) == 0;
	}

	/** Hangs up another one, and sometimes a smaller one that has grown together with it. */
	static void add(List<Icicle> icicles, Random shape, int column, float limit, float grown) {
		@Nullable Form last = icicles.isEmpty() ? null : icicles.getLast().form;
		Form form = other(shape, last);

		if (limit > 8 && shape.nextInt(3) == 0) {
			int beside = column + (shape.nextBoolean() ? 3 : -3);
			icicles.add(new Icicle(shape, beside, limit * shape.nextFloat(0.5F, 0.75F), grown, other(shape, form), false));
		}

		icicles.add(new Icicle(shape, column, limit, grown, form, true));
	}

	private static Form other(Random shape, @Nullable Form form) {
		Form[] forms = Form.values();
		return form == null ? forms[shape.nextInt(forms.length)] : forms[(form.ordinal() + shape.nextInt(1, forms.length)) % forms.length];
	}

	boolean isSeen() {
		return this.length >= 2;
	}

	private int root(int length) {
		int root = this.limit > 12 ? 5 : this.limit > 7 ? 4 : 3;
		int full = switch (this.form) {
			case NEEDLE -> root - 2;
			case DROP -> root - 1;
			case CONE -> root + 1;
			case BROKEN, KNOTTED -> root;
		};
		return Math.min(full, 1 + length / 2);
	}

	/** How many rows at the end are the drop. On a short one it would look like a cross. */
	private int drop(int length) {
		return this.form == Form.DROP && length > 7 ? 3 : 0;
	}

	private int width(int y, int length) {
		int root = this.root(length);
		int rest = length - y;
		float share = rest / (float) length;
		return Math.max(1, switch (this.form) {
			case NEEDLE -> Math.round(root * (float) Math.sqrt(share));
			case CONE -> (int) Math.ceil(root * share);
			case BROKEN -> Math.round(root * (0.65F + 0.35F * share)) - (rest == 1 && root > 3 ? 1 : 0);
			case DROP -> rest <= this.drop(length) ? rest == 1 ? 1 : 3 : Math.round(root * (1.4F * share - 0.4F));
			case KNOTTED -> Math.round(root * share) + ((y + this.firstRing) % this.rings == 0 && y > 0 && rest > 1 ? 1 : 0);
		});
	}

	/** The first column of a row, counted from the one that it hangs from. */
	int left(int y, int length) {
		int width = this.width(y, length);
		int root = this.root(length);

		if (length - y <= this.drop(length)) {
			// Around the thread that it hangs from.
			return Math.round((root - 1) * this.side) - root / 2 - width / 2;
		}

		return Math.round((root - width) * this.side) - root / 2 - (y == 0 ? this.ledgeLeft : 0);
	}

	/** The column after the last one of a row. */
	int right(int y, int length) {
		int width = this.width(y, length);
		return this.left(y, length) + width + (y == 0 ? this.ledgeLeft + this.ledgeRight : 0);
	}

	/** The light comes from the top left, as on everything in the game. */
	int color(int x, int y, int length) {
		return COLORS[this.shade(x - this.left(y, length), y, this.right(y, length) - this.left(y, length), length)];
	}

	private int shade(int x, int y, int width, int length) {
		int rest = length - y;
		boolean ring = (y + this.firstRing) % this.rings == 0;

		if (y == 0) {
			// The shadow of the window.
			return x == 0 || x == width - 1 ? 3 : 2;
		}

		if (rest <= this.drop(length)) {
			return rest == 1 ? 3 : x == 0 && rest == this.drop(length) ? 0 : x + 1;
		}

		if (this.form == Form.BROKEN && rest <= 2) {
			// The light falls through where it broke off.
			return x == width - 1 ? 2 : 1;
		}

		if (width == 1) {
			return rest == 1 ? this.form == Form.CONE ? 3 : 1 : ring ? 0 : 2;
		}

		if (x == width - 1) {
			return width == 2 ? 3 : 4;
		}

		if (this.clear) {
			return x == (width > 3 ? 1 : 0) && y > length / 5 && y < length * 3 / 5 ? 0 : x == 0 ? 2 : 3;
		}

		if (x == 0) {
			return width < 4 ? ring ? 1 : 0 : 2;
		}

		return Math.min(x == 1 && width >= 4 ? ring ? 2 : 0 : x + (ring ? 1 : 0), 3);
	}
}
