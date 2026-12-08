package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.cable.ClipCover;
import com.ravecraft.mod.world.ClientSide;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.context.BlockPlaceContext;

/**
 * Keeps players from placing a block in the cell a clip sits in, on both sides so that no ghost block shows. Blocks
 * that move by themselves (sand, pistons, water) are not held back: the clip lets go as when its block disappears.
 */
public final class ClipGuard {
	private ClipGuard() {
	}

	/**
	 * Whether a player's block may not go where it is aimed, because a clip sits there. Tells the player so on the
	 * server.
	 *
	 * @param context the placement
	 * @return true when the placement must fail
	 */
	public static boolean blocks(BlockPlaceContext context) {
		if (context.getPlayer() == null) {
			return false;
		}
		if (!(context.getLevel() instanceof ServerLevel level)) {
			return ClientSide.of(context.getLevel()).localCables().covers(context.getClickedPos());
		}
		boolean covered = ClipCover.covered(CableNetwork.get(level).graph(), CableDevice.pos(context.getClickedPos()));
		if (covered && context.getPlayer() instanceof ServerPlayer player) {
			player.sendOverlayMessage(Component.translatable("message.ravecraft.cable.clip_in_the_way"));
		}
		return covered;
	}
}
