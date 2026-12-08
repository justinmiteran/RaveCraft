package com.ravecraft.mod.item;

import com.ravecraft.mod.world.cable.NetworkSelections;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** The network tester: a click on a device, a clip or a loose end shows the system it belongs to. */
public class NetworkTesterItem extends Item {
	/**
	 * A network tester.
	 *
	 * @param properties the item's properties
	 */
	public NetworkTesterItem(Properties properties) {
		super(properties);
	}

	/** A click in the air: nothing is aimed at, so it only ends the selection. */
	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer server) {
			NetworkSelections.of(server.level().getServer()).clear(server);
		}
		return InteractionResult.SUCCESS;
	}
}
