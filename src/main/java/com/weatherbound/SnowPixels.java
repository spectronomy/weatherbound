package com.weatherbound;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;

/** Bits of the game's snow block texture, drawn as one element because there are thousands of them. */
record SnowPixels(List<Bit> bits, Matrix3x2f pose, TextureSetup textureSetup, ScreenRectangle bounds, @Nullable ScreenRectangle scissorArea, int tint) implements GuiElementRenderState {
	private static final Identifier SNOW_BLOCK = Identifier.withDefaultNamespace("textures/block/snow.png");
	private static final float TEXTURE_SIZE = 16;

	record Bit(float x, float y, float width, float height, int color) {
	}

	static SnowPixels on(GuiGraphicsExtractor graphics, int color) {
		TextureHandle texture = Minecraft.getInstance().getTextureManager().getTexture(SNOW_BLOCK);
		return new SnowPixels(new ArrayList<>(), new Matrix3x2f(graphics.pose()), TextureSetup.singleTexture(texture.textureView(), texture.sampler()),
				new ScreenRectangle(0, 0, graphics.guiWidth(), graphics.guiHeight()), graphics.scissorStack.peek(), ARGB.opaque(color));
	}

	void add(float x, float y, float width, float height, int color) {
		this.addUntinted(x, y, width, height, ARGB.multiply(color, this.tint));
	}

	void addUntinted(float x, float y, float width, float height, int color) {
		this.bits.add(new Bit(x, y, width, height, color));
	}

	void submit(GuiGraphicsExtractor graphics) {
		if (!this.bits.isEmpty()) {
			graphics.guiRenderState.addGuiElement(this);
		}
	}

	@Override
	public void buildVertices(VertexConsumer vertices) {
		for (Bit bit : this.bits) {
			this.vertex(vertices, bit, 0, 0);
			this.vertex(vertices, bit, 0, bit.height);
			this.vertex(vertices, bit, bit.width, bit.height);
			this.vertex(vertices, bit, bit.width, 0);
		}
	}

	private void vertex(VertexConsumer vertices, Bit bit, float right, float down) {
		float x = bit.x + right;
		float y = bit.y + down;
		vertices.addVertexWith2DPose(this.pose, x, y).setUv(x / TEXTURE_SIZE, y / TEXTURE_SIZE).setColor(bit.color);
	}

	@Override
	public GuiPipeline pipeline() {
		return GuiPipeline.TEXTURED;
	}
}
