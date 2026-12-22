package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.core.cable.device.DevicePos;
import java.util.Collection;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.server.level.ServerLevel;

/** Called once per tick and level with the devices whose cables changed or were checked. */
@FunctionalInterface
interface CableDevicesTouched {
	/** The event; listeners register at initialization. */
	Event<CableDevicesTouched> EVENT = EventFactory.createArrayBacked(CableDevicesTouched.class,
			listeners -> (level, devices) -> {
				for (CableDevicesTouched listener : listeners) {
					listener.touched(level, devices);
				}
			});

	/**
	 * Devices of {@code level} were touched.
	 *
	 * @param level the level
	 * @param devices those devices, never an empty collection
	 */
	void touched(ServerLevel level, Collection<DevicePos> devices);
}
