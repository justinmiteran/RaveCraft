package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.core.queue.SpeakerQueue;
import com.ravecraft.mod.core.speaker.HostTracker;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;

/**
 * Server registry of where each speaker id lives, so audio follows the id rather than a block position: a placed
 * block, a player carrying the item (reported every tick from {@code inventoryTick}) or the item on the ground. When a
 * host is lost for good, {@link #tick} decides what happens to its session.
 */
public final class SpeakerHosts {
	private final AudioParts parts;
	private final MinecraftServer server;
	private final HostTracker<SpeakerHost> hostTracker = new HostTracker<>();
	/**
	 * Id last placed at each block host: a block entity first registers with its construction id, then gets the
	 * item's id (or a creative refresh), and the stale id must be forgotten, not left pointing at the block.
	 */
	private final Map<SpeakerHost.Block, UUID> idsByBlock = new HashMap<>();
	/** Last queue seen for each tracked id: what a session is paused at once its host is out of reach (a chest). */
	private final Map<UUID, SpeakerQueue> lastQueues = new HashMap<>();
	/** Speakers that came with a chunk still loading, registered on the next tick. */
	private final List<PlacedSpeaker> loading = new ArrayList<>();

	SpeakerHosts(AudioParts parts) {
		this.parts = parts;
		this.server = parts.server();
	}

	/**
	 * The hosts of {@code server}.
	 *
	 * @param server the server
	 * @return its hosts
	 */
	public static SpeakerHosts of(MinecraftServer server) {
		return AudioParts.of(server).hosts();
	}

	/** Follows speaker blocks and item entities as they load and unload. */
	public static void init() {
		ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((blockEntity, level) -> {
			if (blockEntity instanceof PlacedSpeaker speaker) {
				of(level.getServer()).loaded(level, speaker);
			}
		});
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof ItemEntity item) {
				DroppedSpeakers.of(level.getServer()).dropped(item);
			}
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
			if (entity instanceof ItemEntity item) {
				DroppedSpeakers.of(level.getServer()).droppedRemoved(item);
			}
		});
	}

	/**
	 * A speaker block appeared, set in the world or read with its chunk. In the second case the chunk is not there yet
	 * for whoever asks: looking the speaker up now would wait for the chunk forever.
	 */
	private void loaded(ServerLevel level, PlacedSpeaker speaker) {
		ChunkPos chunk = ChunkPos.containing(speaker.getBlockPos());
		if (level.getChunkSource().getChunkNow(chunk.x(), chunk.z()) == null) {
			loading.add(speaker);
		} else {
			placed(speaker);
		}
	}

	/** Registers the speakers whose chunk was loading, except those already gone again. */
	private void registerLoading() {
		List<PlacedSpeaker> ready = List.copyOf(loading);
		loading.clear();
		ready.stream().filter(speaker -> !speaker.isRemoved()).forEach(this::placed);
	}

	/**
	 * The speaker {@code id} where it is now; empty when unknown, lost, or its host is not loaded.
	 *
	 * @param id the speaker's id
	 * @return the speaker, or empty
	 */
	public Optional<SpeakerHandle> handle(UUID id) {
		return hostTracker.host(id).flatMap(host -> SpeakerLookup.handle(server, host, id));
	}

	/**
	 * Registers a placed or loaded speaker block; a copy of an id already placed elsewhere gets a fresh id.
	 *
	 * @param speaker the speaker
	 */
	public void placed(PlacedSpeaker speaker) {
		if (!(speaker.getLevel() instanceof ServerLevel level)) {
			return;
		}
		long tick = level.getServer().getTickCount();
		SpeakerHost.Block host = blockHost(level, speaker.getBlockPos());
		UUID previous = idsByBlock.get(host);
		// The previous id no longer exists anywhere: drop it with no grace, so it never expires against this block.
		if (previous != null && !previous.equals(speaker.data().id()) && hostTracker.host(previous).equals(Optional.of(host))) {
			forgetId(previous);
		}
		HostTracker.Verdict verdict = hostTracker.place(speaker.data().id(), host, tick);
		if (verdict == HostTracker.Verdict.DUPLICATE) {
			speaker.setData(speaker.data().withId(UUID.randomUUID()));
			verdict = hostTracker.place(speaker.data().id(), host, tick);
			// Clients open the screen by the id they hold: send them the new one.
			level.sendBlockUpdated(speaker.getBlockPos(), speaker.getBlockState(), speaker.getBlockState(), Block.UPDATE_CLIENTS);
		}
		idsByBlock.put(host, speaker.data().id());
		arrived(new BlockHandle(level, speaker.getBlockPos(), speaker), verdict);
	}

	/**
	 * The block was broken or its chunk unloaded: the id is lost, and expires unless it shows up again.
	 *
	 * @param speaker the speaker
	 */
	public void removed(PlacedSpeaker speaker) {
		if (!(speaker.getLevel() instanceof ServerLevel level)) {
			return;
		}
		SpeakerHost.Block host = blockHost(level, speaker.getBlockPos());
		idsByBlock.remove(host, speaker.data().id());
		hostTracker.lose(speaker.data().id(), host, level.getServer().getTickCount());
	}

	/**
	 * The speaker item burnt, exploded or was otherwise destroyed: its session ends for good.
	 *
	 * @param id the speaker's id
	 */
	public void destroyed(UUID id) {
		parts.playback().stopAt(id);
		forgetId(id);
		parts.parked().remove(id);
		// Open screens close: the next flush finds the speaker gone.
		parts.watchers().markDirty(id);
	}

	/**
	 * {@code player} is leaving: the speakers it carries pause, their position written into its inventory.
	 *
	 * @param player the player
	 */
	public void disconnected(ServerPlayer player) {
		// Only on a disconnect: walks the tracked ids rather than keeping an index per player.
		for (UUID id : List.copyOf(lastQueues.keySet())) {
			if (hostTracker.host(id).orElse(null) instanceof SpeakerHost.Carrier carrier && carrier.player().equals(player.getUUID())) {
				SpeakerQueue last = lastQueues.get(id);
				// Searches the leaving player itself, which may already be out of the player list.
				SpeakerLookup.findCarried(player, id).ifPresentOrElse(
						stack -> parts.playback().pauseRemoved(new CarrierHandle(player, stack, carrier.place())),
						() -> parts.playback().detach(id, last));
				forgetId(id);
				parts.watchers().markDirty(id);
			}
		}
		parts.parked().carrierLeft(player.getUUID());
	}

	/**
	 * A host of {@code handle}'s id reported or was placed. A session parked when it was lost gets its queue back
	 * (and plays again if asked); a playing one that moved tells its listeners where it is now.
	 */
	void arrived(SpeakerHandle handle, HostTracker.Verdict verdict) {
		UUID id = handle.id();
		lastQueues.put(id, handle.data().queue());
		if (!parts.parked().arrived(handle) && verdict == HostTracker.Verdict.MOVED && parts.playback().isPlaying(id)) {
			parts.hostNotices().notice(id);
		}
	}

	/** The queue of {@code id} was written where it lives; kept for when that host is no longer reachable. */
	void stored(UUID id, SpeakerQueue queue) {
		if (hostTracker.contains(id)) {
			lastQueues.put(id, queue);
		}
	}

	/**
	 * Called once per server tick: registers the speakers that came with their chunk, retries drops that met a live host, then settles the ids whose host was lost
	 * for {@link HostTracker#LOST_AFTER_TICKS}. A carried speaker that went into a chest, or a drop taken by a
	 * hopper, pauses and plays again once carried; a block or a drop unloaded with its chunk pauses; a drop that
	 * despawned stops.
	 */
	public void tick() {
		registerLoading();
		parts.drops().retry();
		for (HostTracker.Expired<SpeakerHost> expired : hostTracker.expire(server.getTickCount())) {
			if (settle(expired)) {
				// Open screens close (or refresh): the next flush finds the speaker gone.
				parts.watchers().markDirty(expired.id());
			}
		}
	}

	/**
	 * Settles an id whose host was lost for good, by its last host; returns false when a carrier still holds it
	 * where nothing ticks it, which keeps it playing.
	 */
	private boolean settle(HostTracker.Expired<SpeakerHost> expired) {
		UUID id = expired.id();
		SpeakerQueue last = lastQueues.remove(id);
		parts.carried().forget(id);
		switch (expired.lastHost()) {
			case SpeakerHost.Carrier carrier -> {
				if (parts.carried().reportUnticked(carrier, id)) {
					return false;
				}
				parts.parked().park(id, last, true, carrier.player());
			}
			case SpeakerHost.Dropped _ -> parts.parked().settleDrop(id, last, parts.drops().takeLoss(id));
			case SpeakerHost.Block _ -> parts.parked().park(id, last, false, null);
		}
		return true;
	}

	private void forgetId(UUID id) {
		hostTracker.forget(id);
		lastQueues.remove(id);
		parts.drops().forget(id);
		parts.carried().forget(id);
	}

	/**
	 * Whether {@code id} is known, hosted or in its grace after a loss; for tests and diagnostics.
	 *
	 * @param id the speaker's id
	 * @return true when the id is tracked
	 */
	public boolean isTracked(UUID id) {
		return hostTracker.contains(id);
	}

	/** The tracker of every speaker id's host, shared with {@link DroppedSpeakers}. */
	HostTracker<SpeakerHost> tracker() {
		return hostTracker;
	}

	private SpeakerHost.Block blockHost(ServerLevel level, BlockPos pos) {
		return new SpeakerHost.Block(level.dimension(), pos);
	}
}
