package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.cable.CableGraph;
import com.ravecraft.mod.core.cable.Device;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.NetworkSnapshot;
import com.ravecraft.mod.network.Net;
import com.ravecraft.mod.network.payload.NetworkViewPayload;
import com.ravecraft.mod.registry.ModItems;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * The cable system each player selected with the network tester, sent to that player only. A selection is rebuilt
 * when a device of its system is touched, at most once every {@link #RESEND_TICKS}; nothing else runs per tick but
 * the check of the hand of the players who hold one. Nothing is saved.
 */
public final class NetworkSelections {
	/** The fewest ticks between two sends of a selection that changed: at most two per second. */
	public static final int RESEND_TICKS = 10;
	private static final Map<UUID, Selection> SELECTIONS = new HashMap<>();

	private NetworkSelections() {
	}

	/** What a player selected, and what they were last sent. */
	private static final class Selection {
		private final ResourceKey<Level> dimension;
		private DevicePos anchor;
		private NetworkSnapshot last;
		private NetworkSnapshot shown;
		private long sent;
		private boolean dirty;

		Selection(ResourceKey<Level> dimension, DevicePos anchor, NetworkSnapshot last) {
			this.dimension = dimension;
			this.anchor = anchor;
			this.last = last;
			this.shown = last;
		}
	}

	/** Follows the players who hold a selection and the cables of their systems. */
	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(NetworkSelections::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SELECTIONS.remove(
				handler.getPlayer().getUUID()));
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> clear(newPlayer));
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> clear(
				player));
		CableChanges.onTouched(NetworkSelections::touched);
	}

	/**
	 * Selects the system a device belongs to at once, and sends it to the player, at most once every
	 * {@link #RESEND_TICKS}: a click that follows another too closely is sent by the tick loop when the window opens.
	 *
	 * @param player the player
	 * @param anchor a device of the system
	 * @return false, and nothing kept, when no cable holds a device there
	 */
	public static boolean select(ServerPlayer player, DevicePos anchor) {
		ServerLevel level = player.level();
		Optional<NetworkSnapshot> snapshot = NetworkSnapshot.of(CableNetwork.get(level).graph(), anchor);
		if (snapshot.isEmpty()) {
			return false;
		}
		Selection selection = new Selection(level.dimension(), anchor, snapshot.get());
		Selection previous = SELECTIONS.put(player.getUUID(), selection);
		if (previous != null && now(player) - previous.sent < RESEND_TICKS) {
			selection.shown = previous.shown;
			selection.sent = previous.sent;
			selection.dirty = true;
		} else {
			deliver(player, selection, snapshot.get());
		}
		return true;
	}

	/** Sends a snapshot as what the player sees of a selection, and opens a new window. */
	private static void deliver(ServerPlayer player, Selection selection, NetworkSnapshot snapshot) {
		selection.shown = snapshot;
		selection.sent = now(player);
		selection.dirty = false;
		send(player, snapshot);
	}

	/**
	 * Forgets what a player selected, and tells their client when there was something.
	 *
	 * @param player the player
	 */
	public static void clear(ServerPlayer player) {
		if (SELECTIONS.remove(player.getUUID()) != null) {
			Net.send(player, NetworkViewPayload.CLEAR);
		}
	}

	/**
	 * The device a player's selection follows.
	 *
	 * @param player the player
	 * @return the anchor, empty without a selection
	 */
	public static Optional<DevicePos> anchor(ServerPlayer player) {
		return Optional.ofNullable(SELECTIONS.get(player.getUUID())).map(selection -> selection.anchor);
	}

	/**
	 * The snapshot last sent to a player.
	 *
	 * @param player the player
	 * @return the snapshot, empty without a selection
	 */
	public static Optional<NetworkSnapshot> lastSent(ServerPlayer player) {
		return Optional.ofNullable(SELECTIONS.get(player.getUUID())).map(selection -> selection.shown);
	}

	private static long now(ServerPlayer player) {
		return player.level().getServer().getTickCount();
	}

	/** Checks the players who hold a selection, and resends those that changed. */
	private static void tick(MinecraftServer server) {
		if (SELECTIONS.isEmpty()) {
			return;
		}
		for (Map.Entry<UUID, Selection> entry : List.copyOf(SELECTIONS.entrySet())) {
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			update(entry.getKey(), player, entry.getValue());
		}
	}

	private static void update(UUID id, @Nullable ServerPlayer player, Selection selection) {
		if (player == null || player.hasDisconnected()) {
			SELECTIONS.remove(id);
		} else if (!keeps(player, selection)) {
			clear(player);
		} else if (selection.dirty && now(player) - selection.sent >= RESEND_TICKS) {
			refresh(player, selection);
		}
	}

	/** Whether a player may keep their selection: alive, in its dimension, the tester in the main hand. */
	private static boolean keeps(ServerPlayer player, Selection selection) {
		return !player.isRemoved() && player.isAlive() && player.level().dimension().equals(selection.dimension)
				&& player.getMainHandItem().is(ModItems.NETWORK_TESTER);
	}

	/**
	 * Rebuilds a selection that changed from its anchor, and sends it. Only a broken anchor moves to another member;
	 * an anchor still standing but cut off from every cable clears the selection.
	 */
	private static void refresh(ServerPlayer player, Selection selection) {
		CableGraph graph = CableNetwork.get(player.level()).graph();
		boolean moves = graph.device(selection.anchor).isEmpty() && broken(player.level(), selection);
		Optional<NetworkSnapshot> snapshot = moves ? moved(graph, selection)
				: NetworkSnapshot.of(graph, selection.anchor);
		if (snapshot.isEmpty()) {
			clear(player);
			return;
		}
		selection.last = snapshot.get();
		deliver(player, selection, snapshot.get());
	}

	/**
	 * Whether the anchor's block is no longer the device it was: broken, replaced, or in a chunk no longer loaded. The
	 * graph forgets a device left without any cable too, so it cannot tell a cut-off anchor from a broken one.
	 */
	private static boolean broken(ServerLevel level, Selection selection) {
		BlockPos pos = CableDevice.blockPos(selection.anchor);
		if (!CableChanges.loaded(level, pos)) {
			return true;
		}
		Optional<Device> known = selection.last.devices().stream()
				.filter(node -> node.pos().equals(selection.anchor)).map(NetworkSnapshot.Node::device).findFirst();
		BlockState state = level.getBlockState(pos);
		return known.map(device -> !CableDevice.matches(state, device))
				.orElseGet(() -> !(level.getBlockEntity(pos) instanceof CableDevice));
	}

	/** The system of the first other member still linked, which becomes the anchor. */
	private static Optional<NetworkSnapshot> moved(CableGraph graph, Selection selection) {
		for (DevicePos member : selection.last.members()) {
			Optional<NetworkSnapshot> snapshot = member.equals(selection.anchor) ? Optional.empty()
					: NetworkSnapshot.of(graph, member);
			if (snapshot.isPresent()) {
				selection.anchor = member;
				return snapshot;
			}
		}
		return Optional.empty();
	}

	/** Marks to rebuild the selections of {@code level} whose system holds a touched device. */
	private static void touched(ServerLevel level, Collection<DevicePos> devices) {
		for (Selection selection : SELECTIONS.values()) {
			if (!selection.dirty && selection.dimension.equals(level.dimension())) {
				selection.dirty = devices.stream().anyMatch(selection.last.members()::contains);
			}
		}
	}

	private static void send(ServerPlayer player, NetworkSnapshot snapshot) {
		List<NetworkViewPayload.Entry> devices = snapshot.devices().stream()
				.map(node -> new NetworkViewPayload.Entry(CableDevice.blockPos(node.pos()),
						NetworkNames.key(player.level(), node.pos(), node.device()), node.rank(),
						node.device().isPlayer(), node.place()))
				.toList();
		Net.send(player, new NetworkViewPayload(Optional.of(
				new NetworkViewPayload.View(devices, snapshot.wires(), snapshot.summary()))));
	}
}
