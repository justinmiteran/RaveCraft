package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.config.AcousticConfig;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.Clip;
import com.ravecraft.mod.core.cable.SocketSpots;
import com.ravecraft.mod.item.AudioCableItem;
import com.ravecraft.mod.network.Net;
import com.ravecraft.mod.network.payload.CablePendingPayload;
import com.ravecraft.mod.registry.ModItems;
import java.util.ArrayList;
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
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The cables players started and did not plug at the other end yet. Nothing is saved; the clips cost items, given back on cancel. */
public final class PendingCables {
	/** Where a player holds a cable, as a fraction of their height. */
	private static final double HAND_HEIGHT = 0.6;
	/** The middle of a block, from its corner. */
	private static final double CENTRE = 0.5;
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
	 * @param clips the clips fixed so far, from the start
	 * @param paid how many cable items the clips cost, given back if the cable is cancelled
	 */
	public record Start(ResourceKey<Level> level, BlockPos pos, int socket, int color, List<Clip> clips, int paid) {
		/**
		 * Copies the clips.
		 *
		 * @param level the level
		 * @param pos the device
		 * @param socket its socket
		 * @param color the colour of the cable
		 * @param clips the clips fixed so far
		 * @param paid the items the clips cost
		 */
		public Start {
			clips = List.copyOf(clips);
		}

		Start with(List<Clip> newClips, int newPaid) {
			return new Start(level, pos, socket, color, newClips, newPaid);
		}
	}

	/** Watches the players who started a cable, and tells the others of them. */
	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(PendingCables::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(PendingCables::stopping);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> cancel(handler.getPlayer()));
		EntityTrackingEvents.START_TRACKING.register((entity, watcher) -> {
			if (entity instanceof ServerPlayer player && STARTS.containsKey(player.getUUID())) {
				Net.send(watcher, payload(player));
			}
		});
	}

	/** Gives the clips back to the online players before their data is saved, then forgets every start. */
	private static void stopping(MinecraftServer server) {
		List.copyOf(server.getPlayerList().getPlayers()).forEach(PendingCables::cancel);
		STARTS.clear();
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
		STARTS.put(player.getUUID(),
				new Start(player.level().dimension(), pos.immutable(), socket, color, List.of(), 0));
		tell(player);
	}

	/** Adds a clip to the cable a player started; {@code paid} tells whether a cable item was used for it. */
	static void addClip(ServerPlayer player, Clip clip, boolean paid) {
		Start start = STARTS.get(player.getUUID());
		if (start == null) {
			return;
		}
		List<Clip> clips = new ArrayList<>(start.clips);
		clips.add(clip);
		STARTS.put(player.getUUID(), start.with(clips, start.paid + (paid ? 1 : 0)));
		tell(player);
	}

	/** Keeps only {@code kept} of the clips of a started cable, and gives back the {@code refunded} items. */
	static void prune(ServerPlayer player, List<Clip> kept, int refunded) {
		Start start = STARTS.get(player.getUUID());
		if (start == null) {
			return;
		}
		STARTS.put(player.getUUID(), start.with(kept, start.paid - refunded));
		refund(player, start.color, refunded);
		tell(player);
	}

	/** Gives {@code count} cables back: into the inventory of a living player, at the feet of a dead one. */
	private static void refund(ServerPlayer player, int color, int count) {
		if (count <= 0) {
			return;
		}
		ItemStack stack = CableDrops.stack(color, count);
		if (player.isAlive()) {
			player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
			return;
		}
		ItemEntity item = new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), stack);
		item.setDefaultPickUpDelay();
		player.level().addFreshEntity(item);
	}

	/**
	 * Where the cable of a player passes last: its latest clip, or else its start socket. When the start's chunk is not
	 * loaded, its socket is not known: the middle of its block stands for it.
	 *
	 * @param level the level
	 * @param start the started cable
	 * @return that point, empty when the start's chunk is loaded but its device is gone
	 */
	static Optional<Vec> last(ServerLevel level, Start start) {
		if (!start.clips.isEmpty()) {
			return Optional.of(start.clips.get(start.clips.size() - 1).spot());
		}
		if (!CableChanges.loaded(level, start.pos)) {
			return Optional.of(new Vec(start.pos.getX() + CENTRE, start.pos.getY() + CENTRE, start.pos.getZ() + CENTRE));
		}
		return CableChanges.device(level, start.pos)
				.map(device -> SocketSpots.of(device, CableDevice.pos(start.pos), start.socket));
	}

	/**
	 * Forgets the cable a player started, if any.
	 *
	 * @param player the player
	 */
	public static void cancel(ServerPlayer player) {
		Start start = STARTS.remove(player.getUUID());
		if (start != null) {
			refund(player, start.color, start.paid);
			tell(player);
		}
	}

	/**
	 * Forgets the cable a player started once it is laid: its clips are part of it now, so nothing is given back.
	 *
	 * @param player the player
	 */
	static void laid(ServerPlayer player) {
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

	/**
	 * Whether the cable a player started still reaches their hand. A start whose chunk unloaded is kept: only a device
	 * really gone lets the cable go.
	 */
	private static boolean reaches(ServerPlayer player, Start start) {
		if (!player.level().dimension().equals(start.level) || gone(player.level(), start.pos)) {
			return false;
		}
		Optional<Vec> spot = last(player.level(), start);
		return spot.isPresent() && player.position().add(0, player.getBbHeight() * HAND_HEIGHT, 0)
				.distanceTo(new Vec3(spot.get().x(), spot.get().y(), spot.get().z()))
				<= AcousticConfig.get().cables().maxLength();
	}

	/** Whether the device at {@code pos} was removed: its chunk is loaded and it is not there. */
	private static boolean gone(ServerLevel level, BlockPos pos) {
		return CableChanges.loaded(level, pos) && CableChanges.device(level, pos).isEmpty();
	}

	private static CablePendingPayload payload(ServerPlayer player) {
		return new CablePendingPayload(player.getId(),
				of(player).map(start -> new CablePendingPayload.Start(start.pos, start.socket, start.color, start.clips)));
	}

	private static void tell(ServerPlayer player) {
		CablePendingPayload payload = payload(player);
		Net.send(player, payload);
		PlayerLookup.tracking(player).forEach(watcher -> Net.send(watcher, payload));
	}
}
