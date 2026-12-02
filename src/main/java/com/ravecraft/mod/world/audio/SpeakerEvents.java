package com.ravecraft.mod.world.audio;

import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

/** Wires the speakers' playback, hosts and watchers to the server's join, disconnect, tick and stop events. */
public final class SpeakerEvents {
	private SpeakerEvents() {
	}

	/** Registers the handlers; called once from the mod's initializer. */
	public static void init() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
				SpeakerPlayback.of(server).onJoin(handler.player));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			AudioParts parts = AudioParts.of(server);
			UUID id = handler.player.getUUID();
			parts.watchers().forget(id);
			parts.nowPlaying().forget(id);
			parts.hostNotices().forget(id);
			// Before its sessions end: the speakers it carries pause where they are, in its saved inventory.
			parts.hosts().disconnected(handler.player);
			parts.playback().onDisconnect(id);
		});
		SpeakerHosts.init();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			AudioParts parts = AudioParts.of(server);
			parts.hosts().tick();
			parts.playback().tick();
			parts.watchers().flush();
		});
		// The state dies with the server; only the playing positions must reach the save.
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> SpeakerPlayback.of(server).pauseAll());
	}
}
