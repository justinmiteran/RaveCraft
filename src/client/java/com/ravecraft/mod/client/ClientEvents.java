package com.ravecraft.mod.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

/** The one place where RaveCraft listens to the client's ticks and connections, and hands them to its parts. */
final class ClientEvents {
	private ClientEvents() {
	}

	/** Listens to the client's ticks and connections; called once, by {@link RaveCraftClient}. */
	static void register() {
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> SessionParts.of(handler).close());
	}
}
