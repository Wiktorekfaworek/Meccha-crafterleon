package pl.meccha.client;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.mojang.blaze3d.platform.NativeImage;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import pl.meccha.PaintPayload;

/**
 * Edytor farby. LPM maluje, PPM pobiera kolor.
 * Po prawej paleta i tekstura bloku, na ktory patrzyles.
 */
public class PaintScreen extends Screen {
	/** Sciana modelu: miejsce w skorze (u,v) i miejsce na ekranie (x,y), w pikselach skory. */
	private record Face(int u, int v, int w, int h, int x, int y) { }

	private static final Face[] FACES = {
			// przod
			new Face(8, 8, 8, 8, 4, 0), new Face(44, 20, 4, 12, 0, 8), new Face(20, 20, 8, 12, 4, 8),
			new Face(36, 52, 4, 12, 12, 8), new Face(4, 20, 4, 12, 4, 20), new Face(20, 52, 4, 12, 8, 20),
			// tyl
			new Face(24, 8, 8, 8, 22, 0), new Face(44, 52, 4, 12, 18, 8), new Face(32, 20, 8, 12, 22, 8),
			new Face(52, 20, 4, 12, 30, 8), new Face(28, 52, 4, 12, 22, 20), new Face(12, 20, 4, 12, 26, 20),
			// prawy bok
			new Face(0, 8, 8, 8, 36, 0), new Face(40, 20, 4, 12, 38, 8), new Face(0, 20, 4, 12, 38, 20),
			// lewy bok
			new Face(16, 8, 8, 8, 46, 0), new Face(40, 52, 4, 12, 48, 8), new Face(24, 52, 4, 12, 48, 20),
			// gora: glowa, ramiona
			new Face(8, 0, 8, 8, 56, 0), new Face(20, 16, 8, 4, 56, 10),
			new Face(44, 16, 4, 4, 56, 16), new Face(36, 48, 4, 4, 60, 16),
	};

	private static final int[] BASIC = {
			0xFFFFFFFF, 0xFF9D9D97, 0xFF474F52, 0xFF1D1D21, 0xFF835432, 0xFFB02E26,
			0xFFF9801D, 0xFFFED83D, 0xFF5E7C16, 0xFF80C71F, 0xFF3AB3DA, 0xFF3C44AA,
	};

	private enum Tool {
		PIXEL("Pedzel: piksel"), FACE("Pedzel: sciana"), TEXTURE("Pedzel: tekstura");

		final String label;

		Tool(String label) {
			this.label = label;
		}
	}

	private final int[] skin = new int[64 * 64];
	private final List<Integer> palette = new ArrayList<>();
	private int[] blockTexture; // 16x16 albo null
	private int color = 0xFFFFFFFF;
	private Tool tool = Tool.PIXEL;
	private int cell, left, top;

	public PaintScreen(Minecraft client) {
		super(Component.literal("Malowanie"));

		int[] current = PaintStore.pixels(client.player.getUUID());

		if (current != null) {
			System.arraycopy(current, 0, skin, 0, skin.length);
		} else {
			Arrays.fill(skin, 0xFFFFFFFF);
		}

		loadBlockTexture(client);

		for (int c : BASIC) palette.add(c);
	}

	/** Wczytuje teksture bloku pod celownikiem (z aktualnej paczki zasobow). */
	private void loadBlockTexture(Minecraft client) {
		if (!(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;

		var state = client.level.getBlockState(hit.getBlockPos());
		Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
		String name = id.getPath();
		String base = name.replaceAll("_(stairs|slab|wall|fence|fence_gate|carpet)$", "");

		for (String candidate : new String[] {name, name + "_side", name + "_top",
				base, base + "s", base + "_planks", base + "_wool"}) {
			var resource = client.getResourceManager().getResource(
					Identifier.fromNamespaceAndPath(id.getNamespace(), "textures/block/" + candidate + ".png"));
			if (resource.isEmpty()) continue;

			try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
				if (image.getWidth() < 16 || image.getHeight() < 16) continue;

				blockTexture = new int[256];
				int step = image.getWidth() / 16;

				for (int i = 0; i < 256; i++) {
					blockTexture[i] = image.getPixel(i % 16 * step, i / 16 * step) | 0xFF000000;
				}

				tool = Tool.TEXTURE;
				return;
			} catch (java.io.IOException e) {
				return;
			}
		}
	}

	@Override
	protected void init() {
		cell = Math.max(2, Math.min((width - 90) / 64, (height - 70) / 32));
		left = 8;
		top = 20;

		int y = height - 24;
		int w = Math.min(90, (width - 16) / 5);

		addRenderableWidget(Button.builder(Component.literal(tool.label), button -> {
			tool = Tool.values()[(tool.ordinal() + 1) % Tool.values().length];
			if (tool == Tool.TEXTURE && blockTexture == null) tool = Tool.PIXEL;
			button.setMessage(Component.literal(tool.label));
		}).bounds(8, y, w, 20).build());

		addRenderableWidget(Button.builder(Component.literal("Caly model"), b -> {
			for (Face face : FACES) fill(face);
			// wewnetrzne sciany, ktorych nie widac w edytorze
			boolean useTexture = tool == Tool.TEXTURE && blockTexture != null;

			for (int i = 0; i < skin.length; i++) {
				if (!isShown(i % 64, i / 64)) {
					skin[i] = useTexture ? blockTexture[(i / 64 % 16) * 16 + i % 16] : color;
				}
			}
		}).bounds(8 + w, y, w, 20).build());

		addRenderableWidget(Button.builder(Component.literal("Ciemniej"), b -> color = shade(color, 0.9F))
				.bounds(8 + w * 2, y, w, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Jasniej"), b -> color = shade(color, 1.1F))
				.bounds(8 + w * 3, y, w, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Zapisz"), b -> {
			send(toBytes(skin));
			onClose();
		}).bounds(8 + w * 4, y, w, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Zmyj farbe"), b -> {
			send(new byte[0]);
			onClose();
		}).bounds(width - 80, 2, 76, 16).build());
	}

	private void send(byte[] data) {
		ClientPlayNetworking.send(new PaintPayload(minecraft.player.getUUID(), data));
	}

	private static byte[] toBytes(int[] argb) {
		byte[] out = new byte[PaintPayload.SIZE];

		for (int i = 0; i < argb.length; i++) {
			out[i * 4] = (byte) (argb[i] >>> 24);
			out[i * 4 + 1] = (byte) (argb[i] >>> 16);
			out[i * 4 + 2] = (byte) (argb[i] >>> 8);
			out[i * 4 + 3] = (byte) argb[i];
		}

		return out;
	}

	private static int shade(int argb, float factor) {
		int r = Math.min(255, Math.round(((argb >> 16) & 255) * factor));
		int g = Math.min(255, Math.round(((argb >> 8) & 255) * factor));
		int b = Math.min(255, Math.round((argb & 255) * factor));
		return 0xFF000000 | r << 16 | g << 8 | b;
	}

	private static boolean isShown(int u, int v) {
		for (Face f : FACES) {
			if (u >= f.u && u < f.u + f.w && v >= f.v && v < f.v + f.h) return true;
		}

		return false;
	}

	/** Zamalowuje sciane kolorem albo tekstura bloku. */
	private void fill(Face f) {
		for (int i = 0; i < f.w; i++) {
			for (int j = 0; j < f.h; j++) {
				int value = tool == Tool.TEXTURE && blockTexture != null
						? blockTexture[(f.y + j) % 16 * 16 + (f.x + i) % 16]
						: color;
				skin[(f.v + j) * 64 + f.u + i] = value;
			}
		}
	}

	private int paletteX() {
		return left + 64 * cell + 8;
	}

	private void click(double mx, double my, int mouseButton) {
		for (Face f : FACES) {
			int i = (int) Math.floor((mx - left) / cell) - f.x;
			int j = (int) Math.floor((my - top) / cell) - f.y;
			if (i < 0 || j < 0 || i >= f.w || j >= f.h) continue;

			int index = (f.v + j) * 64 + f.u + i;

			if (mouseButton == 1) {
				color = skin[index];
			} else if (tool == Tool.PIXEL) {
				skin[index] = color;
			} else {
				fill(f);
			}

			return;
		}

		// paleta: 4 kolumny po 12 px
		int px = (int) Math.floor((mx - paletteX()) / 12);
		int py = (int) Math.floor((my - top) / 12);

		if (px >= 0 && px < 4 && py >= 0 && py * 4 + px < palette.size()) {
			color = palette.get(py * 4 + px);
			if (tool == Tool.TEXTURE) tool = Tool.PIXEL;
			rebuildWidgets();
			return;
		}

		// podglad tekstury bloku: klik bierze kolor piksela
		int tx = (int) Math.floor((mx - paletteX()) / 3);
		int ty = (int) Math.floor((my - top - 42) / 3);

		if (blockTexture != null && tx >= 0 && tx < 16 && ty >= 0 && ty < 16) {
			color = blockTexture[ty * 16 + tx];
			if (tool == Tool.TEXTURE) tool = Tool.PIXEL;
			rebuildWidgets();
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) return true;
		click(event.x(), event.y(), event.button());
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (tool == Tool.PIXEL && event.button() == 0) {
			click(event.x(), event.y(), 0);
			return true;
		}

		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		graphics.centeredText(font, "Przod | Tyl | Boki | Gora    (LPM maluj, PPM pobierz kolor)", width / 2, 6, 0xFFFFFFFF);

		for (Face f : FACES) {
			for (int i = 0; i < f.w; i++) {
				for (int j = 0; j < f.h; j++) {
					int x = left + (f.x + i) * cell;
					int y = top + (f.y + j) * cell;
					graphics.fill(x, y, x + cell, y + cell, skin[(f.v + j) * 64 + f.u + i]);
				}
			}
		}

		for (int i = 0; i < palette.size(); i++) {
			int x = paletteX() + i % 4 * 12;
			int y = top + i / 4 * 12;
			graphics.fill(x, y, x + 11, y + 11, palette.get(i));
		}

		if (blockTexture != null) {
			for (int i = 0; i < 256; i++) {
				int x = paletteX() + i % 16 * 3;
				int y = top + 42 + i / 16 * 3;
				graphics.fill(x, y, x + 3, y + 3, blockTexture[i]);
			}
		}

		// wybrany kolor
		graphics.fill(paletteX(), top + 96, paletteX() + 48, top + 112, color);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
