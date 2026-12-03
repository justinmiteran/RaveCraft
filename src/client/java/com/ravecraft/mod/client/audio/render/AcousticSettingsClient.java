package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.acoustics.settings.AcousticSettings;

/** The acoustic model received from the server; defaults until it arrives. Lives as long as the connection. Any thread. */
public final class AcousticSettingsClient {
	private volatile AcousticSettings settings = AcousticSettings.DEFAULT;

	/**
	 * Takes the settings the server sent.
	 *
	 * @param received the server's settings
	 */
	public void set(AcousticSettings received) {
		settings = received;
	}

	/**
	 * The settings in force.
	 *
	 * @return the current acoustic settings
	 */
	public AcousticSettings get() {
		return settings;
	}
}
