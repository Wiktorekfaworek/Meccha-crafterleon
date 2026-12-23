package pl.meccha;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Pistolet szukajacego. Prawy przycisk strzela. */
public class PistolItem extends Item {
	public PistolItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player user, InteractionHand hand) {
		if (user instanceof ServerPlayer shooter) {
			if (shooter.getCooldowns().isOnCooldown(shooter.getItemInHand(hand))) return InteractionResult.FAIL;
			if (!Game.shoot(shooter)) return InteractionResult.FAIL;

			shooter.getCooldowns().addCooldown(shooter.getItemInHand(hand), 20);
		}

		return InteractionResult.SUCCESS;
	}
}
