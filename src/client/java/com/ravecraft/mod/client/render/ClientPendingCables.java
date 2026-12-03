package com.ravecraft.mod.client.render;

import com.ravecraft.mod.network.payload.CablePendingPayload;
import com.ravecraft.mod.world.cable.PendingStart;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.entity.player.Player;

/** The cables hanging from the hands of the players this client sees. Lives as long as the connection. Client thread only. */
public final class ClientPendingCables {
	private final Map<Integer, PendingStart> starts = new HashMap<>();

	/**
	 * Takes what the server said of the cable a player holds.
	 *
	 * @param payload the notice
	 */
	public void put(CablePendingPayload payload) {
		payload.start().ifPresentOrElse(start -> starts.put(payload.playerEntityId(), start),
				() -> starts.remove(payload.playerEntityId()));
	}

	/**
	 * Forgets the cable of a player no longer seen.
	 *
	 * @param entityId the network id of the player
	 */
	public void forget(int entityId) {
		starts.remove(entityId);
	}

	/**
	 * Whether a player started a cable of a colour.
	 *
	 * @param player the player
	 * @param color the colour, or {@link com.ravecraft.mod.core.cable.Segment#NO_COLOR}
	 * @return true when the server told this client of such a cable
	 */
	public boolean started(Player player, int color) {
		PendingStart start = starts.get(player.getId());
		return start != null && start.color() == color;
	}

	/**
	 * The cables started, by the network id of the player who holds each.
	 *
	 * @return where each starts
	 */
	public Map<Integer, PendingStart> all() {
		return Map.copyOf(starts);
	}
}
