package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.config.AcousticConfig;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.Device;
import com.ravecraft.mod.core.cable.SocketSpots;
import com.ravecraft.mod.item.AudioCableItem;
import com.ravecraft.mod.network.Net;
import com.ravecraft.mod.network.payload.CablePendingPayload;
import com.ravecraft.mod.registry.ModItems;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The cables players started and did not plug at the other end yet. Nothing is saved, and no item is used. */
public final class PendingCables {
	/** Where a player holds a cable, as a fraction of their height. */
	private static final double HAND_HEIGHT = 0.6;
	private static final Map<UUID, Start> STARTS = new HashMap<>();

	private PendingCables() {
	}

	/**
	 * Where a player started a cable.
	 *
	 * @param level the level
	 * @param pos the device
	 * @param socket its socket
	 * @param color the colour of the cable, or {@link com.ravecraft.mod.core.cable.Segment#NO_COLOR}
	 */
	public record Start(ResourceKey<Level> level, BlockPos pos, int socket, int color) {
	}

	/** Watches the players who started a cable, and tells the others of them. */
	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(PendingCables::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> STARTS.clear());
		EntityTrackingEvents.START_TRACKING.register((entity, watcher) -> {
			if (entity instanceof ServerPlayer player && STARTS.containsKey(player.getUUID())) {
				Net.send(watcher, payload(player));
			}
		});
	}

	/**
	 * The cable a player started.
	 *
	 * @param player the player
	 * @return where it starts, if any
	 */
	public static Optional<Start> of(ServerPlayer player) {
		return Optional.ofNullable(STARTS.get(player.getUUID()));
	}

	/** Remembers that a player started a cable. */
	static void start(ServerPlayer player, BlockPos pos, int socket, int color) {
		STARTS.put(player.getUUID(), new Start(player.level().dimension(), pos.immutable(), socket, color));
		tell(player);
	}

	/**
	 * Forgets the cable a player started, if any.
	 *
	 * @param player the player
	 */
	public static void cancel(ServerPlayer player) {
		if (STARTS.remove(player.getUUID()) != null) {
			tell(player);
		}
	}

	/**
	 * Cancels the cables whose player went away or whose device is gone.
	 *
	 * @param server the server
	 */
	public static void tick(MinecraftServer server) {
		for (Map.Entry<UUID, Start> entry : List.copyOf(STARTS.entrySet())) {
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			if (player == null) {
				STARTS.remove(entry.getKey());
			} else if (!holds(player, entry.getValue().color) || !reaches(player, entry.getValue())) {
				cancel(player);
			}
		}
	}

	private static boolean holds(ServerPlayer player, int color) {
		return player.isAlive() && Stream.of(player.getMainHandItem(), player.getOffhandItem())
				.anyMatch(stack -> stack.is(ModItems.AUDIO_CABLE) && AudioCableItem.color(stack) == color);
	}

	private static boolean reaches(ServerPlayer player, Start start) {
		if (!player.level().dimension().equals(start.level)) {
			return false;
		}
		Optional<Device> device = CableChanges.device(player.level(), start.pos);
		return device.isPresent() && distance(player, device.get(), start) <= AcousticConfig.get().cables().maxLength();
	}

	private static double distance(ServerPlayer player, Device device, Start start) {
		Vec spot = SocketSpots.of(device, CableDevice.pos(start.pos), start.socket);
		return player.position().add(0, player.getBbHeight() * HAND_HEIGHT, 0)
				.distanceTo(new Vec3(spot.x(), spot.y(), spot.z()));
	}

	private static CablePendingPayload payload(ServerPlayer player) {
		return new CablePendingPayload(player.getId(),
				of(player).map(start -> new CablePendingPayload.Start(start.pos, start.socket, start.color, List.of())));
	}

	private static void tell(ServerPlayer player) {
		CablePendingPayload payload = payload(player);
		Net.send(player, payload);
		PlayerLookup.tracking(player).forEach(watcher -> Net.send(watcher, payload));
	}
}
