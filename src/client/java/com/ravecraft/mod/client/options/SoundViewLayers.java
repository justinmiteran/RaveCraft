package com.ravecraft.mod.client.options;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.acoustics.debug.view.SoundViewMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugScreenEntryList;
import net.minecraft.resources.Identifier;

/** Which layers of the in-world sound view the player turned on, in the debug options (F3 + F6). */
public final class SoundViewLayers {
	/** The direct paths, the blocks they lose in and the detours. */
	public static final Identifier PATHS = RaveCraft.id("sound_paths");
	/** The room probes: rays, room summary and echo. */
	public static final Identifier ROOMS = RaveCraft.id("sound_rooms");

	private SoundViewLayers() {
	}

	/**
	 * The layers shown now.
	 *
	 * @return the current mode
	 */
	public static SoundViewMode mode() {
		DebugScreenEntryList entries = Minecraft.getInstance().debugEntries;
		return SoundViewMode.of(entries.isCurrentlyEnabled(PATHS), entries.isCurrentlyEnabled(ROOMS));
	}
}
