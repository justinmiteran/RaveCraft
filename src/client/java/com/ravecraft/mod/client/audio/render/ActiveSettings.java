package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.client.SessionParts;
import com.ravecraft.mod.core.acoustics.settings.AcousticSettings;
import net.minecraft.client.Minecraft;

/** The acoustic settings of the current connection, or the defaults out of a game. Any thread. */
public final class ActiveSettings {
	private ActiveSettings() {
	}

	/**
	 * The settings in force.
	 *
	 * @return the current connection's settings, or {@link AcousticSettings#DEFAULT}
	 */
	public static AcousticSettings get() {
		return SessionParts.current(Minecraft.getInstance()).map(s -> s.settings().get()).orElse(AcousticSettings.DEFAULT);
	}
}
