package com.ravecraft.mod.client.render;

import com.ravecraft.mod.network.payload.CablePendingPayload;
import com.ravecraft.mod.world.cable.PendingStart;
import com.ravecraft.mod.world.cable.LocalCableClips;
import com.ravecraft.mod.world.cable.LocalCableStart;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.world.entity.player.Player;

/** The cables hanging from the hands of the players this client sees. Client thread only. */
public final class ClientPendingCables {
	private static final Map<Integer, PendingStart> STARTS = new HashMap<>();

	private ClientPendingCables() {
	}

	/** Receives them from the server, forgets those of the players no longer seen, and tells the cable item of them. */
	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(CablePendingPayload.TYPE, (payload, context) -> put(payload));
		ClientEntityEvents.ENTITY_UNLOAD.register((entity, level) -> STARTS.remove(entity.getId()));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			STARTS.clear();
			LocalCableClips.clear();
		});
		LocalCableStart.set(ClientPendingCables::started);
	}

	private static void put(CablePendingPayload payload) {
		payload.start().ifPresentOrElse(start -> STARTS.put(payload.playerEntityId(), start),
				() -> STARTS.remove(payload.playerEntityId()));
	}

	/**
	 * Whether a player started a cable of a colour.
	 *
	 * @param player the player
	 * @param color the colour, or {@link com.ravecraft.mod.core.cable.Segment#NO_COLOR}
	 * @return true when the server told this client of such a cable
	 */
	public static boolean started(Player player, int color) {
		PendingStart start = STARTS.get(player.getId());
		return start != null && start.color() == color;
	}

	/**
	 * The cables started, by the network id of the player who holds each.
	 *
	 * @return where each starts
	 */
	public static Map<Integer, PendingStart> all() {
		return Map.copyOf(STARTS);
	}
}
