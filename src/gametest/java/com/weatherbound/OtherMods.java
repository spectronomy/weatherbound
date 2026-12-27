package com.weatherbound;

/** Switches for what popular menu mods do to screens, so that it can be tested without them. */
public final class OtherMods {
	/** FancyMenu, when a layout has a background of its own. */
	public static boolean replaceBackground;
	/** Smooth GUI, while a screen opens: everything but the background is somewhere else. */
	public static boolean moveScreen;
	/** FancyMenu, when a layout hides buttons. */
	public static boolean hideButtons;

	private OtherMods() {
	}
}
