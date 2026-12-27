package com.weatherbound;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2f;
//? if >=26.4 {
import net.minecraft.client.gui.GuiPipeline;
//?} elif >=1.21.6 {
/*import net.minecraft.client.renderer.RenderPipelines;
*///?} elif >=1.21.2 {
/*import net.minecraft.client.renderer.RenderType;
*///?}
//? if <1.21.6
//import org.joml.Matrix4f;

/** The steps of drawing that differ between the versions of the game. */
final class Drawing {
	private Drawing() {
	}

	static void push(GuiGraphicsExtractor graphics) {
		//? if >=1.21.6
		graphics.pose().pushMatrix();
		//? else
		//graphics.pose().pushPose();
	}

	static void pop(GuiGraphicsExtractor graphics) {
		//? if >=1.21.6
		graphics.pose().popMatrix();
		//? else
		//graphics.pose().popPose();
	}

	static void move(GuiGraphicsExtractor graphics, float x, float y) {
		//? if >=1.21.6
		graphics.pose().translate(x, y);
		//? else
		//graphics.pose().translate(x, y, 0);
	}

	static void scale(GuiGraphicsExtractor graphics, float scale) {
		//? if >=1.21.6
		graphics.pose().scale(scale, scale);
		//? else
		//graphics.pose().scale(scale, scale, 1);
	}

	/** Before 1.21.6 height decides what covers what: items are at up to 200, the one on the pointer at 382 and tooltips at 400. */
	static void raise(GuiGraphicsExtractor graphics, int height) {
		//? if <1.21.6
		//graphics.pose().translate(0, 0, height);
	}

	static Matrix3x2f pose(GuiGraphicsExtractor graphics) {
		//? if >=1.21.6 {
		return new Matrix3x2f(graphics.pose());
		//?} else {
		/*Matrix4f pose = graphics.pose().last().pose();
		return new Matrix3x2f(pose.m00(), pose.m01(), pose.m10(), pose.m11(), pose.m30(), pose.m31());
		*///?}
	}

	static void setPose(GuiGraphicsExtractor graphics, Matrix3x2f pose) {
		//? if >=1.21.6 {
		graphics.pose().set(pose);
		//?} else {
		/*Matrix4f whole = graphics.pose().last().pose();
		whole.set(pose.m00, pose.m01, 0, 0, pose.m10, pose.m11, 0, 0, 0, 0, 1, 0, pose.m20, pose.m21, whole.m32(), 1);
		*///?}
	}

	static void sprite(GuiGraphicsExtractor graphics, Identifier sprite, int x, int y, int width, int height) {
		//? if >=26.4
		graphics.blitSprite(GuiPipeline.TEXTURED, sprite, x, y, width, height);
		//? elif >=1.21.6
		//graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, width, height);
		//? elif >=1.21.2
		//graphics.blitSprite(RenderType::guiTextured, sprite, x, y, width, height);
		//? else
		//graphics.blitSprite(sprite, x, y, width, height);
	}

	/** Draws a whole picture file. */
	static void picture(GuiGraphicsExtractor graphics, Identifier picture, int x, int y, int width, int height) {
		picture(graphics, picture, x, y, 0, 0, width, height, width, height, width, height, -1);
	}

	/** Draws a part of a picture file, which can be mirrored and can go over its edges. */
	static void picture(GuiGraphicsExtractor graphics, Identifier picture, int x, int y, float u, float v, int width, int height,
			int partWidth, int partHeight, int pictureWidth, int pictureHeight, int color) {
		//? if >=26.4
		graphics.blit(GuiPipeline.TEXTURED, picture, x, y, u, v, width, height, partWidth, partHeight, pictureWidth, pictureHeight, color);
		//? elif >=1.21.6
		//graphics.blit(RenderPipelines.GUI_TEXTURED, picture, x, y, u, v, width, height, partWidth, partHeight, pictureWidth, pictureHeight, color);
		//? elif >=1.21.2
		//graphics.blit(RenderType::guiTextured, picture, x, y, u, v, width, height, partWidth, partHeight, pictureWidth, pictureHeight, color);
		//? else {
		/*graphics.innerBlit(picture, x, x + width, y, y + height, 0, u / pictureWidth, (u + partWidth) / pictureWidth, v / pictureHeight, (v + partHeight) / pictureHeight,
				(color >> 16 & 255) / 255.0F, (color >> 8 & 255) / 255.0F, (color & 255) / 255.0F, (color >>> 24) / 255.0F);
		*///?}
	}

	static int withAlpha(float alpha, int color) {
		return ARGB.color(Mth.floor(alpha * 255), color);
	}
}
