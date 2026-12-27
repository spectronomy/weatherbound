package com.weatherbound;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Vector2f;

/** A snowball on its way from the player into the screen, which is why it gets smaller. */
final class Snowball {
	private static final Identifier TEXTURE = Identifier.withDefaultNamespace("textures/item/snowball.png");
	private static final int SIZE = 16;
	private static final float FLIGHT_SECONDS = 0.35F;
	private static final float ARC = 30;

	private final Vector2f from;
	final Vector2f target;
	private float age;

	Snowball(Vector2f from, Vector2f target) {
		this.from = from;
		this.target = target;
	}

	/** Returns whether it is still in the air. */
	boolean advance(float seconds) {
		this.age += seconds;
		return this.age < FLIGHT_SECONDS;
	}

	void extract(GuiGraphicsExtractor graphics) {
		float progress = this.age / FLIGHT_SECONDS;
		float scale = Mth.lerp(progress, 3, 0.8F);
		Vector2f place = new Vector2f(this.from).lerp(this.target, progress);
		graphics.pose().pushMatrix();
		graphics.pose().translate(place.x, place.y - ARC * Mth.sin(progress * Mth.PI));
		graphics.pose().scale(scale, scale);
		graphics.blit(GuiPipeline.TEXTURED, TEXTURE, -SIZE / 2, -SIZE / 2, 0, 0, SIZE, SIZE, SIZE, SIZE);
		graphics.pose().popMatrix();
	}
}
