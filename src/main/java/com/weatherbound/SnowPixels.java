package com.weatherbound;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
//? if >=1.21.6 {
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;
//?} elif >=1.21.2 {
/*import net.minecraft.client.renderer.RenderType;
*///?} else {
/*import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
*///?}
//? if <1.21.6
//import org.joml.Matrix4f;
//? if >=26.4
import net.minecraft.client.gui.GuiPipeline;
//? if >=1.21.6 && <26.4
//import net.minecraft.client.renderer.RenderPipelines;
//? if >=1.21.6 && <26.3
//import com.mojang.blaze3d.pipeline.RenderPipeline;
//? if >=26.3 && <26.4
//import com.mojang.renderpearl.api.pipeline.RenderPipeline;

/** Bits of the game's snow block texture, drawn as one element because there are thousands of them. */
//? if >=1.21.6 {
record SnowPixels(List<Bit> bits, Matrix3x2f pose, TextureSetup textureSetup, ScreenRectangle bounds, @Nullable ScreenRectangle scissorArea, int tint) implements GuiElementRenderState {
//?} else
//record SnowPixels(List<Bit> bits, int tint) {
	private static final Identifier SNOW_BLOCK = Identifier.withDefaultNamespace("textures/block/snow.png");
	private static final float TEXTURE_SIZE = 16;

	record Bit(float x, float y, float width, float height, int color) {
	}

	static SnowPixels on(GuiGraphicsExtractor graphics, int color) {
		//? if >=1.21.6 {
		var texture = Minecraft.getInstance().getTextureManager().getTexture(SNOW_BLOCK);
		//? if >=26.4
		var setup = TextureSetup.singleTexture(texture.textureView(), texture.sampler());
		//? elif >=1.21.11
		//var setup = TextureSetup.singleTexture(texture.getTextureView(), texture.getSampler());
		//? else
		//var setup = TextureSetup.singleTexture(texture.getTextureView());
		return new SnowPixels(new ArrayList<>(), Drawing.pose(graphics), setup,
				new ScreenRectangle(0, 0, graphics.guiWidth(), graphics.guiHeight()), graphics.scissorStack.peek(), ARGB.opaque(color));
		//?} else
		//return new SnowPixels(new ArrayList<>(), ARGB.opaque(color));
	}

	void add(float x, float y, float width, float height, int color) {
		this.addUntinted(x, y, width, height, ARGB.multiply(color, this.tint));
	}

	void addUntinted(float x, float y, float width, float height, int color) {
		this.bits.add(new Bit(x, y, width, height, color));
	}

	void submit(GuiGraphicsExtractor graphics) {
		if (this.bits.isEmpty()) {
			return;
		}

		//? if >=26.1 {
		graphics.guiRenderState.addGuiElement(this);
		//?} elif >=1.21.6 {
		/*graphics.guiRenderState.submitGuiElement(this);
		*///?} elif >=1.21.2 {
		/*graphics.drawSpecial(buffers -> this.buildVertices(buffers.getBuffer(RenderType.guiTextured(SNOW_BLOCK)), graphics.pose().last().pose()));
		*///?} else {
		/*graphics.flush();
		RenderSystem.setShaderTexture(0, SNOW_BLOCK);
		RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
		RenderSystem.enableBlend();
		BufferBuilder vertices = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		this.buildVertices(vertices, graphics.pose().last().pose());
		BufferUploader.drawWithShader(vertices.buildOrThrow());
		RenderSystem.disableBlend();
		*///?}
	}

	//? if >=1.21.6 {
	@Override
	//~ if >=1.21.9 'VertexConsumer vertices, float depth' -> 'VertexConsumer vertices'
	public void buildVertices(VertexConsumer vertices) {
	//?} else
	//private void buildVertices(VertexConsumer vertices, Matrix4f pose) {
		for (Bit bit : this.bits) {
			for (int corner = 0; corner < 4; corner++) {
				float x = bit.x + (corner < 2 ? 0 : bit.width);
				float y = bit.y + (corner == 0 || corner == 3 ? 0 : bit.height);
				//? if >=1.21.9
				vertices.addVertexWith2DPose(this.pose, x, y)
				//? elif >=1.21.6
				//vertices.addVertexWith2DPose(this.pose, x, y, depth)
				//? else
				//vertices.addVertex(pose, x, y, 0)
						.setUv(x / TEXTURE_SIZE, y / TEXTURE_SIZE).setColor(bit.color);
			}
		}
	}

	//? if >=26.4 {
	@Override
	public GuiPipeline pipeline() {
		return GuiPipeline.TEXTURED;
	}
	//?} elif >=1.21.6 {
	/*@Override
	public RenderPipeline pipeline() {
		return RenderPipelines.GUI_TEXTURED;
	}
	*///?}
}
