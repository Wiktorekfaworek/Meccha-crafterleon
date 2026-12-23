package pl.meccha.client;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import pl.meccha.PaintPayload;

/** Zamienia piksele od serwera na tekstury graczy. */
public final class PaintStore {
	private static final Map<UUID, int[]> PIXELS = new HashMap<>();
	private static final Map<UUID, Identifier> TEXTURES = new HashMap<>();

	public static Identifier texture(UUID id) {
		return TEXTURES.get(id);
	}

	public static int[] pixels(UUID id) {
		return PIXELS.get(id);
	}

	public static void set(UUID id, byte[] data) {
		if (data.length != PaintPayload.SIZE) {
			remove(id);
			return;
		}

		int[] argb = new int[64 * 64];
		NativeImage image = new NativeImage(64, 64, true);

		for (int i = 0; i < argb.length; i++) {
			argb[i] = (data[i * 4] & 255) << 24 | (data[i * 4 + 1] & 255) << 16
					| (data[i * 4 + 2] & 255) << 8 | (data[i * 4 + 3] & 255);
			image.setPixel(i % 64, i / 64, argb[i]);
		}

		// warstwa zewnetrzna (czapka, kurtka...) musi byc przezroczysta
		clear(image, 32, 0, 32, 16);
		clear(image, 0, 32, 64, 16);
		clear(image, 0, 48, 16, 16);
		clear(image, 48, 48, 16, 16);

		Identifier textureId = Identifier.fromNamespaceAndPath("meccha_crafterleon", "paint/" + id);
		DynamicTexture texture = new DynamicTexture(textureId::toString, image);
		Minecraft.getInstance().getTextureManager().register(textureId, texture);
		texture.upload();

		PIXELS.put(id, argb);
		TEXTURES.put(id, textureId);
	}

	private static void clear(NativeImage image, int x, int y, int w, int h) {
		for (int i = x; i < x + w; i++) {
			for (int j = y; j < y + h; j++) {
				image.setPixel(i, j, 0);
			}
		}
	}

	private static void remove(UUID id) {
		PIXELS.remove(id);
		Identifier textureId = TEXTURES.remove(id);
		if (textureId != null) Minecraft.getInstance().getTextureManager().release(textureId);
	}

	public static void clearAll() {
		for (UUID id : TEXTURES.keySet().toArray(UUID[]::new)) {
			remove(id);
		}
	}
}
