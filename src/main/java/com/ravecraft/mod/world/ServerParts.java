package com.ravecraft.mod.world;

import com.ravecraft.mod.world.audio.AudioNotices;
import com.ravecraft.mod.world.audio.AudioParts;
import net.minecraft.server.MinecraftServer;

/** The state of the game on one server: built with the server, dropped with it, never shared between two servers. */
public final class ServerParts {
	private final AudioParts audio;

	/**
	 * Builds the state of {@code server}.
	 *
	 * @param server the server
	 * @param audioNotices how the speakers tell players what happens
	 */
	public ServerParts(MinecraftServer server, AudioNotices audioNotices) {
		this.audio = new AudioParts(server, audioNotices);
	}

	/**
	 * The state of {@code server}.
	 *
	 * @param server the server
	 * @return its state
	 */
	public static ServerParts of(MinecraftServer server) {
		return ((ModServer) server).ravecraft$parts();
	}

	/**
	 * The speakers' state.
	 *
	 * @return the speakers' state
	 */
	public AudioParts audio() {
		return audio;
	}
}
