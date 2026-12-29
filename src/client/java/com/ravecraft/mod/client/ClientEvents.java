package com.ravecraft.mod.client;

import com.ravecraft.mod.client.audio.render.Acoustics;
import com.ravecraft.mod.core.acoustics.settings.AcousticSettings;
import com.ravecraft.mod.core.mixer.MeterScale;
import com.ravecraft.mod.network.payload.CablePendingPayload;
import com.ravecraft.mod.network.payload.LiftPayload;
import com.ravecraft.mod.network.payload.NetworkViewPayload;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.CommonLifecycleEvents;
import net.minecraft.client.Minecraft;

/**
 * The one place where RaveCraft listens to the client's ticks, loads and payloads, and hands them to its parts. A
 * connection's parts are closed by its listener ({@code ClientPacketListenerMixin}), on the client thread.
 */
final class ClientEvents {
	private ClientEvents() {
	}

	/** Listens to the client's ticks, loads and payloads; called once, by {@link RaveCraftClient}. */
	static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(ClientEvents::tick);
		CommonLifecycleEvents.TAGS_LOADED.register((registries, client) -> {
			if (client) {
				ClientParts.of(Minecraft.getInstance()).acoustics().occlusion().onTagsReloaded();
			}
		});
		ClientEntityEvents.ENTITY_UNLOAD.register((entity, level) -> SessionParts.current(Minecraft.getInstance())
				.ifPresent(s -> s.pendingCables().forget(entity.getId())));
		ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((blockEntity, level) -> SessionParts
				.current(Minecraft.getInstance()).ifPresent(s -> s.meshRefresh().loaded(blockEntity)));
		SessionParts.receive(NetworkViewPayload.TYPE, (s, payload) -> s.networkView().set(payload.view().orElse(null)));
		SessionParts.receive(CablePendingPayload.TYPE, (s, payload) -> s.pendingCables().put(payload));
		SessionParts.receive(LiftPayload.TYPE, (s, payload) -> s.glides().start(payload.notice()));
	}

	/**
	 * The client's tick, its parts in a fixed order: the local streams are fed before the toasts read them, the
	 * settings are published before the renderer refreshes the streams, and the schedulers read fresh streams.
	 */
	private static void tick(Minecraft client) {
		Optional<SessionParts> session = SessionParts.current(client);
		session.ifPresent(s -> {
			s.localPlayback().sendPending();
			s.receivedStreams().tick();
			s.toasts().tick(client);
		});
		Acoustics acoustics = ClientParts.of(client).acoustics();
		acoustics.renderer().settings(session.map(s -> s.settings().get()).orElse(AcousticSettings.DEFAULT));
		acoustics.renderer().clientTick(client);
		acoustics.occlusion().tick(client.level);
		acoustics.reverb().tick(client.level);
		acoustics.meters().fall(MeterScale.DECAY);
		session.ifPresent(s -> {
			s.meshRefresh().tick(client.level);
			s.networkView().tick(client);
			if (!client.isPaused()) {
				s.glides().tick(client.level);
			}
		});
	}
}
