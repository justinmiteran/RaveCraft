package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.blockentity.AmplifierBlockEntity;
import com.ravecraft.mod.core.amp.TripTimer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * Counts down the amplifier channels driven over the trip ratio, and trips those that stay there too long. Only the
 * channels over the ratio are visited each tick; the cables tell when a channel's ratio changes.
 */
public final class AmpTripService {
	private final MinecraftServer server;
	private final Map<Channel, TripTimer> timers = new HashMap<>();

	/** One channel of an amplifier. */
	private record Channel(ResourceKey<Level> dimension, BlockPos pos, int channel) {
	}

	AmpTripService(MinecraftServer server) {
		this.server = server;
	}

	/**
	 * The trip service of {@code server}.
	 *
	 * @param server the server
	 * @return its service
	 */
	public static AmpTripService of(MinecraftServer server) {
		return CableParts.of(server).trips();
	}

	/** Visits the channels counting down at the end of each server tick. */
	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> of(server).tick());
	}

	/**
	 * Feeds a channel's new demand ratio: the countdown starts above the trip ratio and stops below it.
	 *
	 * @param level the amplifier's level
	 * @param amp the amplifier
	 * @param channel 0 for channel A, 1 for channel B
	 * @param ratio its demand relative to the available power
	 */
	public void update(ServerLevel level, BlockPos amp, int channel, double ratio) {
		Channel key = new Channel(level.dimension(), amp.immutable(), channel);
		TripTimer timer = timers.computeIfAbsent(key, k -> new TripTimer());
		timer.update(ratio, server.getTickCount());
		if (!timer.running()) {
			timers.remove(key);
		}
	}

	/**
	 * Whether a channel of the amplifier at {@code amp} is counting down.
	 *
	 * @param level the amplifier's level
	 * @param amp the amplifier
	 * @return true while one of its channels counts down
	 */
	public boolean watches(ServerLevel level, BlockPos amp) {
		return timers.keySet().stream().anyMatch(key -> key.dimension().equals(level.dimension()) && key.pos().equals(amp));
	}

	/** Trips the channels whose countdown ended; forgets those whose amplifier is unloaded or gone. */
	private void tick() {
		long now = server.getTickCount();
		List<Runnable> trips = new ArrayList<>();
		timers.entrySet().removeIf(entry -> done(entry.getKey(), entry.getValue(), now, trips));
		trips.forEach(Runnable::run);
	}

	/** Whether {@code key} is done counting: its amplifier is gone, or it is due and added to {@code trips}. */
	private boolean done(Channel key, TripTimer timer, long now, List<Runnable> trips) {
		ServerLevel level = server.getLevel(key.dimension());
		if (level == null || !CableChanges.loaded(level, key.pos())
				|| !(level.getBlockEntity(key.pos()) instanceof AmplifierBlockEntity amp)) {
			return true;
		}
		if (!timer.due(now)) {
			return false;
		}
		trips.add(() -> amp.trip(key.channel()));
		return true;
	}
}
