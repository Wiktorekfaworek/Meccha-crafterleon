package pl.meccha.client;

import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;

import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

import pl.meccha.PaintPayload;

public class MecchaClient implements ClientModInitializer {
	public static final RenderStateDataKey<Identifier> PAINT =
			RenderStateDataKey.create(() -> "meccha_crafterleon paint");

	@Override
	public void onInitializeClient() {
		KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.meccha_crafterleon.paint", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, KeyMapping.Category.MISC));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (key.consumeClick()) {
				if (client.player != null) client.setScreen(new PaintScreen(client));
			}
		});

		ClientPlayNetworking.registerGlobalReceiver(PaintPayload.TYPE, (payload, context) ->
				PaintStore.set(payload.player(), payload.pixels()));

		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> client.execute(PaintStore::clearAll));
	}
}
