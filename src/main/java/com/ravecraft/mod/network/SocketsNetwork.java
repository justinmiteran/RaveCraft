package com.ravecraft.mod.network;

import com.ravecraft.mod.core.sockets.SocketReport;
import com.ravecraft.mod.network.payload.SocketsPayload;
import com.ravecraft.mod.network.payload.SocketsRequestPayload;
import com.ravecraft.mod.world.cable.CableSockets;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/** Server side of the sockets popup: answers a player who asks what the sockets of a block carry. */
public final class SocketsNetwork {
	/** How many sockets requests a player may send per second: the popup asks once a second. */
	public static final int REQUESTS_PER_SECOND = 2;
	/** How far past their reach a player may still ask, in blocks: the screen stays open as they move. */
	private static final double REACH_BUFFER = 1.0;

	private SocketsNetwork() {
	}

	/** Registers the handler of {@link SocketsRequestPayload}. */
	public static void init() {
		ServerPlayNetworking.registerGlobalReceiver(SocketsRequestPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (PacketLimits.of(player.level().getServer()).allow(PacketLimits.Budget.SOCKETS, player.getUUID(), 1)) {
				answer(player, payload.pos());
			}
		});
	}

	/**
	 * Sends a player the socket reports of a block, or of its whole mixer table, if they can reach it.
	 *
	 * @param player the asker
	 * @param pos the block
	 */
	public static void answer(ServerPlayer player, BlockPos pos) {
		if (player.isWithinBlockInteractionRange(pos, REACH_BUFFER) && player.level().isLoaded(pos)) {
			List<SocketReport> reports = CableSockets.reports(player.level(), pos);
			if (!reports.isEmpty()) {
				Net.send(player, new SocketsPayload(pos, reports));
			}
		}
	}
}
