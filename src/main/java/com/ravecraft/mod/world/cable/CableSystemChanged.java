package com.ravecraft.mod.world.cable;

import java.util.UUID;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.server.level.ServerLevel;

/** Called once per tick for each media player whose cables, speakers or power changed, when the player is loaded. */
@FunctionalInterface
public interface CableSystemChanged {
	/** The event; listeners register at initialization. */
	Event<CableSystemChanged> EVENT = EventFactory.createArrayBacked(CableSystemChanged.class, listeners -> (level, id) -> {
		for (CableSystemChanged listener : listeners) {
			listener.changed(level, id);
		}
	});

	/**
	 * The system of a media player changed.
	 *
	 * @param level its level
	 * @param speakerId the speaker id of the media player
	 */
	void changed(ServerLevel level, UUID speakerId);
}
