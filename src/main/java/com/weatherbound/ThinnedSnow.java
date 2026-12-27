package com.weatherbound;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
//? if >=1.21.4
import net.minecraft.client.renderer.texture.TextureContents;
//? if >=26.4
import net.minecraft.client.renderer.texture.TextureProvider2d;
//? else
//import net.minecraft.client.renderer.texture.SimpleTexture;

/** The game's falling snow, or a resource pack's, with only a share of its flakes left. */
//~ if >=26.4 'SimpleTexture' -> 'TextureProvider2d'
final class ThinnedSnow extends TextureProvider2d {
	private static final Identifier SNOW = Identifier.withDefaultNamespace("textures/environment/snow.png");

	private final int density;

	private ThinnedSnow(int density) {
		//? if <26.4
		//super(SNOW);
		this.density = density;
	}

	static void register(Identifier name, int density) {
		//? if >=26.4
		Minecraft.getInstance().getTextureManager().registerProvider(name, new ThinnedSnow(density));
		//? elif >=1.21.4
		//Minecraft.getInstance().getTextureManager().registerAndLoad(name, new ThinnedSnow(density));
		//? else
		//Minecraft.getInstance().getTextureManager().register(name, new ThinnedSnow(density));
	}

	//? if >=1.21.4 {
	@Override
	//? if >=26.4
	public TextureContents prepareState(ResourceManager resources, Identifier identifier) throws IOException {
	//? else
	//public TextureContents loadContents(ResourceManager resources) throws IOException {
		TextureContents contents = TextureContents.load(resources, SNOW);
		this.thin(contents.image());
		return contents;
	}
	//?} else {
	/*@Override
	protected TextureImage getTextureImage(ResourceManager resources) {
		TextureImage loaded = super.getTextureImage(resources);

		try {
			this.thin(loaded.getImage());
		} catch (IOException exception) {
			// The game asks the picture itself about this next.
		}

		return loaded;
	}
	*///?}

	private void thin(NativeImage image) {
		//? if >=1.21.2
		int[] pixels = image.getPixels();
		//? else
		//int[] pixels = image.getPixelsRGBA();

		for (int pixel : lost(pixels, image.getWidth(), this.density)) {
			//~ if >=1.21.2 'setPixelRGBA' -> 'setPixel'
			image.setPixel(pixel % image.getWidth(), pixel / image.getWidth(), 0);
		}
	}

	/** Always the same flakes for the same picture, and whole ones: pixels that touch are one flake, also across the edges. */
	static List<Integer> lost(int[] pixels, int width, int density) {
		int height = pixels.length / width;
		boolean[] seen = new boolean[pixels.length];
		List<List<Integer>> flakes = new ArrayList<>();

		for (int start = 0; start < pixels.length; start++) {
			if (seen[start] || pixels[start] >>> 24 == 0) {
				continue;
			}

			List<Integer> flake = new ArrayList<>();
			Deque<Integer> next = new ArrayDeque<>(List.of(start));
			seen[start] = true;

			while (!next.isEmpty()) {
				int pixel = next.pop();
				flake.add(pixel);

				for (int neighbor = 0; neighbor < 9; neighbor++) {
					int x = Math.floorMod(pixel % width + neighbor % 3 - 1, width);
					int y = Math.floorMod(pixel / width + neighbor / 3 - 1, height);

					if (!seen[y * width + x] && pixels[y * width + x] >>> 24 != 0) {
						seen[y * width + x] = true;
						next.push(y * width + x);
					}
				}
			}

			flakes.add(flake);
		}

		Collections.shuffle(flakes, new Random(0));
		// Rounded up, so that a pack whose snow is one big haze keeps it.
		return flakes.subList(Math.ceilDiv(flakes.size() * density, 100), flakes.size()).stream().flatMap(List::stream).toList();
	}
}
