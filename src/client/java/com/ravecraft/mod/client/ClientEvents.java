package com.ravecraft.mod.client;

import com.ravecraft.mod.network.payload.CablePendingPayload;
import com.ravecraft.mod.network.payload.NetworkViewPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;

/** The one place where RaveCraft listens to the client's ticks and connections, and hands them to its parts. */
final class ClientEvents {
	private ClientEvents() {
	}

	/** Listens to the client's ticks and connections; called once, by {@link RaveCraftClient}. */
	static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(client -> SessionParts.current(client).ifPresent(s -> tick(client, s)));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> SessionParts.of(handler).close());
		ClientEntityEvents.ENTITY_UNLOAD.register((entity, level) -> SessionParts.current(Minecraft.getInstance())
				.ifPresent(s -> s.pendingCables().forget(entity.getId())));
		ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((blockEntity, level) -> SessionParts
				.current(Minecraft.getInstance()).ifPresent(s -> s.meshRefresh().loaded(blockEntity)));
		SessionParts.receive(NetworkViewPayload.TYPE, (s, payload) -> s.networkView().set(payload.view().orElse(null)));
		SessionParts.receive(CablePendingPayload.TYPE, (s, payload) -> s.pendingCables().put(payload));
	}

	/** The connection's tick, its parts in a fixed order: the local streams are fed before the toasts read them. */
	private static void tick(Minecraft client, SessionParts session) {
		session.localPlayback().sendPending();
		session.receivedStreams().tick();
		session.toasts().tick(client);
		session.meshRefresh().tick(client.level);
		session.networkView().tick(client);
	}
}
