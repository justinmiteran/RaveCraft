package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.block.TowerSpeakerBlock;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.ClipCover;
import com.ravecraft.mod.world.ClientSide;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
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
			return cells(context).stream().anyMatch(ClientSide.of(context.getLevel()).localCables()::covers);
		}
		CableGraph graph = CableNetwork.get(level).graph();
		boolean covered = cells(context).stream().anyMatch(cell -> ClipCover.covered(graph, CableDevice.pos(cell)));
		if (covered && context.getPlayer() instanceof ServerPlayer player) {
			player.sendOverlayMessage(Component.translatable("message.ravecraft.cable.clip_in_the_way"));
		}
		return covered;
	}

	/** The cells the placed block fills: the aimed one, and the one above for a tower. */
	private static List<BlockPos> cells(BlockPlaceContext context) {
		BlockPos pos = context.getClickedPos();
		boolean tower = context.getItemInHand().getItem() instanceof BlockItem item
				&& item.getBlock() instanceof TowerSpeakerBlock;
		return tower ? List.of(pos, pos.above()) : List.of(pos);
	}
}
