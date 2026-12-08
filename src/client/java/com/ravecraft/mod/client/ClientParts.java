package com.ravecraft.mod.client;

import com.ravecraft.mod.client.audio.render.Acoustics;
import com.ravecraft.mod.client.library.Library;
import com.ravecraft.mod.client.screen.ScreenPreferences;
import com.ravecraft.mod.client.audio.render.Acoustics;
import net.minecraft.client.Minecraft;

/**
 * The state of RaveCraft on this client that outlives a connection. Built with {@link Minecraft}, before its first
 * resource load, and dropped with it; its constructor must not touch {@link Minecraft}.
 */
public final class ClientParts {
	private final Acoustics acoustics = new Acoustics();
	private final Library library = new Library();
	private final ScreenPreferences screenPreferences = new ScreenPreferences();

	/** Builds the client's state; called once, by the mixin on {@link Minecraft}. */
	public ClientParts() {
		// Every part is built by its field initializer.
	}

	/**
	 * The acoustic engine.
	 *
	 * @return the engine
	 */
	public Acoustics acoustics() {
		return acoustics;
	}

	/**
	 * The player's music library.
	 *
	 * @return the library
	 */
	public Library library() {
		return library;
	}

	/**
	 * How the player last left the screens.
	 *
	 * @return the screen preferences
	 */
	public ScreenPreferences screenPreferences() {
		return screenPreferences;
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
