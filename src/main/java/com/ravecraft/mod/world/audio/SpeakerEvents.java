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
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> SpeakerPlayback.onJoin(handler.player));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			UUID id = handler.player.getUUID();
			SpeakerWatchers.forget(id);
			NowPlaying.forget(id);
			SpeakerHostNotices.forget(id);
			// Before its sessions end: the speakers it carries pause where they are, in its saved inventory.
			SpeakerHosts.disconnected(handler.player);
			SpeakerPlayback.onDisconnect(server, id);
		});
		SpeakerHosts.init();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			SpeakerHosts.tick(server);
			SpeakerPlayback.tick(server);
			SpeakerWatchers.flush(server);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			SpeakerPlayback.pauseAll(server);
			SpeakerHosts.clear();
			SpeakerWatchers.clear();
		});
	}
}
