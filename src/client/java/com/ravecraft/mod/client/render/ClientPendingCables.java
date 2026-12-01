package com.ravecraft.mod.client.render;

import com.ravecraft.mod.network.payload.CablePendingPayload;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** The cables hanging from the hands of the players this client sees. Client thread only. */
public final class ClientPendingCables {
	private static final Map<Integer, CablePendingPayload.Start> STARTS = new HashMap<>();

	private ClientPendingCables() {
	}

	/** Receives them from the server, and forgets those of the players no longer seen. */
	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(CablePendingPayload.TYPE, (payload, context) -> put(payload));
		ClientEntityEvents.ENTITY_UNLOAD.register((entity, level) -> STARTS.remove(entity.getId()));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> STARTS.clear());
	}

	private static void put(CablePendingPayload payload) {
		payload.start().ifPresentOrElse(start -> STARTS.put(payload.playerEntityId(), start),
				() -> STARTS.remove(payload.playerEntityId()));
	}

	/**
	 * The cables started, by the network id of the player who holds each.
	 *
	 * @return where each starts
	 */
	public static Map<Integer, CablePendingPayload.Start> all() {
		return Map.copyOf(STARTS);
	}
}
