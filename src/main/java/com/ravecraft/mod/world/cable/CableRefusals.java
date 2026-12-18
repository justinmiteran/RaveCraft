package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.core.cable.graph.ConnectResult;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;

/**
 * The message shown to a player whose cable was refused. Stateless.
 */
final class CableRefusals {
	private CableRefusals() {
	}

	/** Tells {@code player} why a cable was refused, from what came of laying it. */
	static InteractionResult refuse(Player player, ConnectResult why) {
		return refuse(player, why.refusalKey());
	}

	/** Tells {@code player} why a cable was refused: {@code message.ravecraft.cable.<key>}. */
	static InteractionResult refuse(Player player, String key) {
		player.sendOverlayMessage(Component.translatable("message.ravecraft.cable." + key));
		return InteractionResult.CONSUME;
	}
}
