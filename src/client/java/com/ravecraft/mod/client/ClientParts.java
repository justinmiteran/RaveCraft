package com.ravecraft.mod.client;

import net.minecraft.client.Minecraft;

/**
 * The state of RaveCraft on this client that outlives a connection. Built with {@link Minecraft}, before its first
 * resource load, and dropped with it; its constructor must not touch {@link Minecraft}.
 */
public final class ClientParts {
	/** Builds the client's state; called once, by the mixin on {@link Minecraft}. */
	public ClientParts() {
		// The parts are added by the following tasks of the client state move.
	}

	/**
	 * The state of the game on {@code minecraft}.
	 *
	 * @param minecraft the client
	 * @return its state
	 */
	public static ClientParts of(Minecraft minecraft) {
		return ((ModClient) minecraft).ravecraft$parts();
	}
}
