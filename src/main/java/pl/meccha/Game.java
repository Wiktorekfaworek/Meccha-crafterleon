package pl.meccha;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.Team;

/** Runda chowanego. Wszystko dziala po stronie serwera. */
public final class Game {
	private enum Phase { IDLE, PREP, SEEK }

	private static final String TEAM = "meccha_hiders";

	private static Phase phase = Phase.IDLE;
	private static int ticksLeft;
	private static int seekTicks;
	private static UUID seeker;
	/** Chowajacy -> czy juz zlapany */
	private static final Map<UUID, Boolean> HIDERS = new HashMap<>();
	private static final Map<UUID, GameType> OLD_MODES = new HashMap<>();

	public static int start(CommandSourceStack source, int prep, int seek, ServerPlayer chosen) {
		MinecraftServer server = source.getServer();
		List<ServerPlayer> players = new ArrayList<>(server.getPlayerList().getPlayers());

		if (phase != Phase.IDLE) {
			source.sendFailure(Component.literal("Runda juz trwa. Uzyj /meccha stop"));
			return 0;
		}

		if (players.size() < 2) {
			source.sendFailure(Component.literal("Potrzeba co najmniej 2 graczy"));
			return 0;
		}

		ServerPlayer it = chosen != null ? chosen
				: players.get(server.overworld().getRandom().nextInt(players.size()));
		seeker = it.getUUID();
		phase = Phase.PREP;
		ticksLeft = prep * 20;
		seekTicks = seek * 20;

		Scoreboard board = server.getScoreboard();
		PlayerTeam team = board.getPlayerTeam(TEAM);
		if (team == null) team = board.addPlayerTeam(TEAM);
		team.setNameTagVisibility(Team.Visibility.NEVER);

		byte[] white = new byte[PaintPayload.SIZE];
		Arrays.fill(white, (byte) 0xFF);

		for (ServerPlayer player : players) {
			OLD_MODES.put(player.getUUID(), player.gameMode.getGameModeForPlayer());
			player.setGameMode(GameType.ADVENTURE);

			if (player == it) {
				player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, ticksLeft, 0, false, false));
				player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticksLeft, 255, false, false));
				Meccha.setPaint(server, player.getUUID(), new byte[0]);
				player.sendSystemMessage(Component.literal("Szukasz! Poczekaj, az inni sie pomaluja."));
			} else {
				HIDERS.put(player.getUUID(), false);
				board.addPlayerToTeam(player.getScoreboardName(), team);
				Meccha.setPaint(server, player.getUUID(), white);
				player.sendSystemMessage(Component.literal("Chowasz sie! Nacisnij R, zeby sie pomalowac."));
			}
		}

		return 1;
	}

	public static boolean canPaint(ServerPlayer player) {
		if (phase == Phase.IDLE) return true;
		return Boolean.FALSE.equals(HIDERS.get(player.getUUID()));
	}

	public static InteractionResult onAttack(ServerPlayer attacker, Entity target) {
		// w trakcie rundy nikt sie nie bije, lapie sie tylko pistoletem
		if (phase == Phase.IDLE || !(target instanceof ServerPlayer)) return InteractionResult.PASS;
		return InteractionResult.FAIL;
	}

	/** Strzal na 40 blokow. Sciany zatrzymuja pocisk. Zwraca false, gdy nie wolno strzelac. */
	public static boolean shoot(ServerPlayer shooter) {
		if (phase != Phase.SEEK || !shooter.getUUID().equals(seeker)) return false;

		ServerLevel level = shooter.level();
		Vec3 from = shooter.getEyePosition();
		Vec3 end = from.add(shooter.getLookAngle().scale(40));
		end = level.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE, shooter)).getLocation();

		ServerPlayer victim = null;
		double best = from.distanceToSqr(end);

		for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
			if (player.level() != level || !Boolean.FALSE.equals(HIDERS.get(player.getUUID()))) continue;

			var point = player.getBoundingBox().inflate(0.1).clip(from, end);

			if (point.isPresent() && from.distanceToSqr(point.get()) < best) {
				best = from.distanceToSqr(point.get());
				victim = player;
			}
		}

		level.playSound(null, shooter.getX(), shooter.getY(), shooter.getZ(),
				SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.0F, 1.4F);

		// smuga pocisku
		Vec3 path = (victim == null ? end : from.add(shooter.getLookAngle().scale(Math.sqrt(best)))).subtract(from);

		for (double d = 1; d < path.length(); d += 0.7) {
			Vec3 p = from.add(path.normalize().scale(d));
			level.sendParticles(ParticleTypes.CRIT, p.x, p.y - 0.15, p.z, 1, 0, 0, 0, 0);
		}

		if (victim != null) catchHider(victim);
		return true;
	}

	private static void catchHider(ServerPlayer victim) {
		HIDERS.put(victim.getUUID(), true);
		victim.setGameMode(GameType.SPECTATOR);
		MinecraftServer server = victim.level().getServer();
		broadcast(server, victim.getScoreboardName() + " znaleziony!");
		checkWin(server);
	}

	public static void tick(MinecraftServer server) {
		if (phase == Phase.IDLE) return;

		ticksLeft--;

		if (ticksLeft % 20 == 0) {
			long free = HIDERS.values().stream().filter(c -> !c).count();
			String text = (phase == Phase.PREP ? "Malowanie: " : "Szukanie: ")
					+ ticksLeft / 20 + " s | ukrytych: " + free;
			var packet = new ClientboundSetActionBarTextPacket(Component.literal(text));

			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				player.connection.send(packet);
			}
		}

		if (ticksLeft > 0) return;

		if (phase == Phase.PREP) {
			phase = Phase.SEEK;
			ticksLeft = seekTicks;
			broadcast(server, "Czas szukac! Prawy przycisk strzela.");

			ServerPlayer it = server.getPlayerList().getPlayer(seeker);
			if (it != null) it.getInventory().add(new ItemStack(Meccha.PISTOL));
		} else {
			broadcast(server, "Koniec czasu. Wygrywaja chowajacy!");
			stop(server);
		}
	}

	private static void checkWin(MinecraftServer server) {
		if (!HIDERS.containsValue(false)) {
			broadcast(server, "Wszyscy znalezieni. Wygrywa szukajacy!");
			stop(server);
		}
	}

	/** Wywolywane, gdy gracz wychodzi z serwera. */
	public static void onLeave(MinecraftServer server, ServerPlayer player) {
		if (phase == Phase.IDLE) return;

		UUID id = player.getUUID();
		restore(server, player);

		if (id.equals(seeker)) {
			broadcast(server, "Szukajacy wyszedl. Koniec rundy.");
			stop(server);
		} else if (HIDERS.remove(id) != null) {
			checkWin(server);
		}
	}

	public static void stop(MinecraftServer server) {
		if (phase == Phase.IDLE) return;
		phase = Phase.IDLE;

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			restore(server, player);
			Meccha.setPaint(server, player.getUUID(), new byte[0]);
		}

		Scoreboard board = server.getScoreboard();
		PlayerTeam team = board.getPlayerTeam(TEAM);
		if (team != null) board.removePlayerTeam(team);

		HIDERS.clear();
		OLD_MODES.clear();
		seeker = null;
	}

	private static void restore(MinecraftServer server, ServerPlayer player) {
		GameType mode = OLD_MODES.remove(player.getUUID());
		if (mode == null) return;

		player.setGameMode(mode);
		player.removeEffect(MobEffects.BLINDNESS);
		player.removeEffect(MobEffects.SLOWNESS);

		var inventory = player.getInventory();

		for (int i = 0; i < inventory.getContainerSize(); i++) {
			if (inventory.getItem(i).is(Meccha.PISTOL)) inventory.setItem(i, ItemStack.EMPTY);
		}
	}

	private static void broadcast(MinecraftServer server, String text) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			player.sendSystemMessage(Component.literal(text));
		}
	}
}
