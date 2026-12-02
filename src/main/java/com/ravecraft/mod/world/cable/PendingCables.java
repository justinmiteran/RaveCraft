package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.config.AcousticConfig;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.Clip;
import com.ravecraft.mod.core.cable.ClipFace;
import com.ravecraft.mod.core.cable.ConnectResult;
import com.ravecraft.mod.core.cable.Lay;
import com.ravecraft.mod.core.cable.LayClips;
import com.ravecraft.mod.core.cable.SocketSpots;
import com.ravecraft.mod.item.AudioCableItem;
import com.ravecraft.mod.registry.ModItems;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The cables players started and did not plug at the other end yet. Nothing is saved; the clips cost items, given back on cancel. */
public final class PendingCables {
	/** How long a clip just fixed or reached stays out of reach of a take-back: longer than a held click repeats. */
	public static final int SETTLE_TICKS = 10;
	/** Where a player holds a cable, as a fraction of their height. */
	private static final double HAND_HEIGHT = 0.6;
	/** The middle of a block, from its corner. */
	private static final double CENTRE = 0.5;
	private final MinecraftServer server;
	private final CableNotices notices;
	private final Map<UUID, Start> starts = new HashMap<>();

	PendingCables(MinecraftServer server, CableNotices notices) {
		this.server = server;
		this.notices = notices;
	}

	/**
	 * The cables started on {@code server}.
	 *
	 * @param server the server
	 * @return its started cables
	 */
	public static PendingCables of(MinecraftServer server) {
		return CableParts.of(server).pending();
	}

	/**
	 * Where a player started a cable.
	 *
	 * @param level the level
	 * @param pos the device
	 * @param socket its socket
	 * @param color the colour of the cable, or {@link com.ravecraft.mod.core.cable.Segment#NO_COLOR}
	 * @param clips the clips fixed so far, from the start
	 * @param paid how many cable items the lay holds, given back if the cable is cancelled: its paid clips, plus one when
	 *        it owns its piece
	 * @param owned whether the lay owns its piece of cable, because it came from the world
	 * @param settled the server tick its end was last fixed or reached, or a click on its clips last held: until
	 *        {@link #SETTLE_TICKS} later, a click on a clip of the lay is a held click repeating, which takes nothing
	 *        back
	 */
	public record Start(ResourceKey<Level> level, BlockPos pos, int socket, int color, List<Clip> clips, int paid,
			boolean owned, long settled) {
		/**
		 * Copies the clips.
		 *
		 * @param level the level
		 * @param pos the device
		 * @param socket its socket
		 * @param color the colour of the cable
		 * @param clips the clips fixed so far
		 * @param paid the items the lay holds
		 * @param owned whether the lay owns its piece
		 * @param settled the tick its end was last fixed or reached
		 */
		public Start {
			clips = List.copyOf(clips);
		}

		Start with(List<Clip> newClips, int newPaid, long newSettled) {
			return new Start(level, pos, socket, color, newClips, newPaid, owned, newSettled);
		}
	}

	/** Watches the players who started a cable, and tells the others of them. */
	public static void init() {
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (entity instanceof ServerPlayer player) {
				of(player.level().getServer()).pause(player);
			}
			return true;
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> of(server).tick());
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> of(server).stopping());
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> of(server).pause(handler.getPlayer()));
		EntityTrackingEvents.START_TRACKING.register((entity, watcher) -> {
			if (entity instanceof ServerPlayer player) {
				of(player.level().getServer()).tracked(player, watcher);
			}
		});
	}

	/** Tells {@code watcher}, who starts seeing {@code player}, of the cable that player lays. */
	private void tracked(ServerPlayer player, ServerPlayer watcher) {
		if (starts.containsKey(player.getUUID())) {
			notices.cablePending(watcher, player.getId(), started(player));
		}
	}

	/** Leaves the cables of the online players hanging before the levels are saved. */
	void stopping() {
		stopping(List.copyOf(server.getPlayerList().getPlayers()));
	}

	/** Leaves the cables of {@code players} hanging, as when the server stops, and forgets their starts. */
	void stopping(List<ServerPlayer> players) {
		players.forEach(this::pause);
		players.forEach(player -> starts.remove(player.getUUID()));
	}

	/** The server tick, which {@link Start#settled} counts in. */
	private static long now(ServerPlayer player) {
		return player.level().getServer().getTickCount();
	}

	/**
	 * The cable a player started.
	 *
	 * @param player the player
	 * @return where it starts, if any
	 */
	public Optional<Start> held(ServerPlayer player) {
		return Optional.ofNullable(starts.get(player.getUUID()));
	}

	/** Remembers that a player started a cable. */
	void start(ServerPlayer player, BlockPos pos, int socket, int color) {
		pause(player);
		starts.put(player.getUUID(),
				new Start(player.level().dimension(), pos.immutable(), socket, color, List.of(), 0, false, now(player)));
		tell(player);
	}

	/**
	 * Starts a lay that owns its piece, from a cable taken out of the world: it holds its clips plus one.
	 *
	 * @param player the player
	 * @param pos the device the cable is plugged into
	 * @param lay the cable in hand
	 */
	public void startFrom(ServerPlayer player, BlockPos pos, Lay lay) {
		pause(player);
		starts.put(player.getUUID(), new Start(player.level().dimension(), pos.immutable(), lay.start().socket(),
				lay.color(), lay.clips(), lay.units(), true, now(player)));
		tell(player);
	}

	/** Adds a clip to the cable a player started; {@code paid} tells whether a cable item was used for it. */
	void addClip(ServerPlayer player, Clip clip, boolean paid) {
		Start start = starts.get(player.getUUID());
		if (start == null) {
			return;
		}
		List<Clip> clips = new ArrayList<>(start.clips);
		clips.add(clip);
		starts.put(player.getUUID(), start.with(clips, start.paid + (paid ? 1 : 0), now(player)));
		tell(player);
	}

	/** Keeps only {@code kept} of the clips of a started cable, and gives back the {@code refunded} items. */
	void prune(ServerPlayer player, List<Clip> kept, int refunded) {
		Start start = starts.get(player.getUUID());
		if (start == null) {
			return;
		}
		starts.put(player.getUUID(), start.with(kept, start.paid - refunded, now(player)));
		refund(player, start.color, refunded);
		tell(player);
	}

	/**
	 * Takes back the clip of a player's lay that a click aims at, with every clip fixed after it: they are refunded,
	 * and the lay goes on from the clip before, or from its socket.
	 *
	 * @param player the player
	 * @param start the lay
	 * @param pos the clicked block
	 * @param face the clicked face
	 * @param hit the clicked point
	 * @return whether the click aimed a clip of the lay; a held click repeating on a clip just fixed or reached takes
	 *         nothing back but is still used up, so that it fixes no clip over it either, and keeps the lay settled:
	 *         only a new click, {@link #SETTLE_TICKS} after the last one, takes clips back
	 */
	boolean takeBack(ServerPlayer player, Start start, BlockPos pos, Direction face, Vec3 hit) {
		OptionalInt aimed = LayClips.aimed(start.clips, CableDevice.pos(pos), ClipFace.valueOf(face.name()),
				new Vec(hit.x, hit.y, hit.z));
		if (aimed.isEmpty()) {
			return false;
		}
		if (now(player) - start.settled < SETTLE_TICKS) {
			starts.put(player.getUUID(), start.with(start.clips, start.paid, now(player)));
			return true;
		}
		int taken = start.clips.size() - aimed.getAsInt();
		int unpaid = start.paid - (start.owned ? 1 : 0);
		prune(player, start.clips.subList(0, aimed.getAsInt()), Math.clamp(taken, 0, Math.max(unpaid, 0)));
		return true;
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
	 * Leaves the cable a player started plugged at its start, hanging from its last clip. A lay with no clip is only
	 * cancelled. A lay that does not own its piece takes one cable of its colour from the inventory (none in creative);
	 * with none, or when the cable cannot be left, the lay is cancelled and refunded.
	 *
	 * @param player the player
	 * @return whether a loose cable was left
	 */
	public boolean pause(ServerPlayer player) {
		Start start = starts.get(player.getUUID());
		if (start == null) {
			return false;
		}
		if (start.clips.isEmpty() || CableClipGesture.keepHeld(player, start).isEmpty() || !ownPiece(player,
				starts.get(player.getUUID()))) {
			cancel(player);
			return false;
		}
		start = starts.get(player.getUUID());
		ServerLevel level = player.level().getServer().getLevel(start.level);
		if (level == null || CableNetwork.get(level).leave(start.pos, start.socket, start.color, start.clips)
				!= ConnectResult.CONNECTED) {
			cancel(player);
			return false;
		}
		starts.remove(player.getUUID());
		tell(player);
		player.sendOverlayMessage(Component.translatable("message.ravecraft.cable.left"));
		return true;
	}

	/** Makes the lay own its piece, taking a cable for it when it did not; false when the player has none. */
	private boolean ownPiece(ServerPlayer player, Start start) {
		if (start.owned) {
			return true;
		}
		boolean taken = player.hasInfiniteMaterials() || take(player, start.color);
		if (taken) {
			starts.put(player.getUUID(), new Start(start.level, start.pos, start.socket, start.color, start.clips,
					start.paid + (player.hasInfiniteMaterials() ? 0 : 1), true, start.settled));
		}
		return taken;
	}

	/** Takes one cable of {@code color} from the inventory or the off hand; false when there is none. */
	private static boolean take(ServerPlayer player, int color) {
		Stream<ItemStack> held = Stream.concat(player.getInventory().getNonEquipmentItems().stream(),
				Stream.of(player.getOffhandItem()));
		Optional<ItemStack> cable = held
				.filter(stack -> stack.is(ModItems.AUDIO_CABLE) && AudioCableItem.color(stack) == color).findFirst();
		cable.ifPresent(stack -> stack.shrink(1));
		return cable.isPresent();
	}

	/**
	 * Forgets the cable a player started, if any.
	 *
	 * @param player the player
	 */
	public void cancel(ServerPlayer player) {
		Start start = starts.remove(player.getUUID());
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
	void laid(ServerPlayer player) {
		if (starts.remove(player.getUUID()) != null) {
			tell(player);
		}
	}

	/**
	 * Pauses the cables whose player died, left their reach, changed dimension or put the cable away, and forgets the
	 * ones whose player went away.
	 */
	public void tick() {
		for (Map.Entry<UUID, Start> entry : List.copyOf(starts.entrySet())) {
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			if (player == null) {
				starts.remove(entry.getKey());
			} else if (!player.isAlive() || !holds(player, entry.getValue().color) || !reaches(player, entry.getValue())) {
				pause(player);
			}
		}
	}

	/** Whether a player holds a cable of {@code color} in either hand: switching to another item pauses the lay. */
	private static boolean holds(ServerPlayer player, int color) {
		return Stream.of(player.getMainHandItem(), player.getOffhandItem())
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
				<= AcousticConfig.of(player.level().getServer()).get().cables().maxLength();
	}

	/** Whether the device at {@code pos} was removed: its chunk is loaded and it is not there. */
	private static boolean gone(ServerLevel level, BlockPos pos) {
		return CableChanges.loaded(level, pos) && CableChanges.device(level, pos).isEmpty();
	}

	private @Nullable PendingStart started(ServerPlayer player) {
		return held(player).map(start -> new PendingStart(start.pos, start.socket, start.color, start.clips)).orElse(null);
	}

	private void tell(ServerPlayer player) {
		PendingStart start = started(player);
		notices.cablePending(player, player.getId(), start);
		PlayerLookup.tracking(player).forEach(watcher -> notices.cablePending(watcher, player.getId(), start));
	}
}
