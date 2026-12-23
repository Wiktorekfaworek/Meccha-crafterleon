package pl.meccha;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;

public class Meccha implements ModInitializer {
	/** Farba kazdego gracza, trzymana na serwerze, zeby nowi gracze tez ja widzieli. */
	private static final Map<UUID, byte[]> PAINTS = new HashMap<>();

	public static final ResourceKey<Item> PISTOL_KEY = ResourceKey.create(Registries.ITEM,
			Identifier.fromNamespaceAndPath("meccha_crafterleon", "pistol"));
	public static Item PISTOL;

	@Override
	public void onInitialize() {
		PISTOL = Registry.register(BuiltInRegistries.ITEM, PISTOL_KEY,
				new PistolItem(new Item.Properties().setId(PISTOL_KEY).stacksTo(1)));

		PayloadTypeRegistry.serverboundPlay().register(PaintPayload.TYPE, PaintPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PaintPayload.TYPE, PaintPayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(PaintPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			int length = payload.pixels().length;

			if (length != 0 && length != PaintPayload.SIZE) return;
			if (!Game.canPaint(player)) return;

			// UUID z pakietu ignorujemy: mozna malowac tylko siebie
			setPaint(context.server(), player.getUUID(), payload.pixels());
		});

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
				PAINTS.forEach((id, pixels) -> sender.sendPacket(new PaintPayload(id, pixels))));

		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			ServerPlayer player = handler.getPlayer();
			Game.onLeave(server, player);
			setPaint(server, player.getUUID(), new byte[0]);
		});

		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide() || !(player instanceof ServerPlayer attacker)) return InteractionResult.PASS;
			return Game.onAttack(attacker, entity);
		});

		ServerTickEvents.END_SERVER_TICK.register(Game::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(Game::stop);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> PAINTS.clear());

		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
				MecchaCommand.register(dispatcher));
	}

	public static void setPaint(MinecraftServer server, UUID id, byte[] pixels) {
		if (pixels.length == 0) {
			PAINTS.remove(id);
		} else {
			PAINTS.put(id, pixels);
		}

		PaintPayload payload = new PaintPayload(id, pixels);

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(player, payload);
		}
	}
}
