package com.ravecraft.mod.world;

/**
 * What the mod adds to a {@code MinecraftServer}, through {@code MinecraftServerMixin}: the state of the game for that
 * server, created with it and dropped with it. Read through {@link ServerParts#of}.
 */
public interface ModServer {
	/**
	 * The state of the game on this server.
	 *
	 * @return the state, never null once the server is built
	 */
	ServerParts ravecraft$parts();
}
