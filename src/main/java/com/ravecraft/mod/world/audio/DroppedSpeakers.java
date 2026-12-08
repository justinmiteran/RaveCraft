package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.component.SpeakerData;
import com.ravecraft.mod.core.speaker.HostTracker;
import com.ravecraft.mod.item.SpeakerItem;
import com.ravecraft.mod.registry.ModDataComponents;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import org.jspecify.annotations.Nullable;

/**
 * Speakers lying on the ground as item entities: they become hosts when they load and are lost when they leave, with
 * how they were lost. Server thread only.
 */
public final class DroppedSpeakers {
	private final AudioParts parts;
	/** Speaker id of each dropped item entity: a pickup empties the stack before the entity unloads. */
	private final Map<UUID, UUID> idsByDrop = new HashMap<>();
	/** How each lost dropped host was lost, read when it expires. */
	private final Map<UUID, DropLoss> dropLosses = new HashMap<>();
	/**
	 * Drops that met a live placed host, tried again at the end of the tick: a broken block drops its item before
	 * its block entity is removed. Still meeting one then, the drop is a copy and gets a fresh id.
	 */
	private final List<ItemEntity> pendingDrops = new ArrayList<>();

	/** How a dropped host was lost. */
	enum DropLoss {
		/** Its stack was emptied: taken by a player or a hopper, where it plays again once carried. */
		PICKED_UP,
		/** Its chunk unloaded (or it changed dimension and was not seen again). */
		UNLOADED,
		/** Despawned or fell out of the world with its stack. */
		GONE
	}

	DroppedSpeakers(AudioParts parts) {
		this.parts = parts;
	}

	/**
	 * The dropped speakers of {@code server}.
	 *
	 * @param server the server
	 * @return its dropped speakers
	 */
	public static DroppedSpeakers of(MinecraftServer server) {
		return AudioParts.of(server).drops();
	}

	/**
	 * A speaker item entity was added to or loaded in a level. Items without a speaker identity, or that do
	 * not play on the ground (a media player), are ignored.
	 *
	 * @param item the item entity
	 */
	public void dropped(ItemEntity item) {
		if (item.level() instanceof ServerLevel level && placeDropped(level, item, false)) {
			pendingDrops.add(item);
		}
	}

	/** Places {@code item} as a dropped host; returns true when it met a live placed host and should be retried. */
	private boolean placeDropped(ServerLevel level, ItemEntity item, boolean retry) {
		SpeakerData data = item.getItem().get(ModDataComponents.SPEAKER);
		if (data == null || item.isRemoved() || !(item.getItem().getItem() instanceof SpeakerItem)) {
			return false;
		}
		HostTracker<SpeakerHost> tracker = parts.hosts().tracker();
		long tick = level.getServer().getTickCount();
		SpeakerHost.Dropped host = new SpeakerHost.Dropped(item.getUUID(), level.dimension());
		HostTracker.Verdict verdict = tracker.place(data.id(), host, tick);
		if (verdict == HostTracker.Verdict.DUPLICATE) {
			if (!retry) {
				return true;
			}
			data = data.withId(UUID.randomUUID());
			item.getItem().set(ModDataComponents.SPEAKER, data);
			verdict = tracker.place(data.id(), host, tick);
		}
		idsByDrop.put(item.getUUID(), data.id());
		parts.hosts().arrived(new DroppedHandle(level, item), verdict);
		return false;
	}

	/**
	 * A speaker item entity left its level: picked up, unloaded with its chunk, despawned or destroyed.
	 *
	 * @param item the item entity
	 */
	public void droppedRemoved(ItemEntity item) {
		pendingDrops.remove(item);
		UUID id = idsByDrop.remove(item.getUUID());
		if (id == null || !(item.level() instanceof ServerLevel level)) {
			return;
		}
		SpeakerHost.Dropped host = new SpeakerHost.Dropped(item.getUUID(), level.dimension());
		HostTracker<SpeakerHost> tracker = parts.hosts().tracker();
		if (!tracker.host(id).equals(Optional.of(host))) {
			return;
		}
		// A chunk hides its entities before it sets their removal reason: no reason yet also means unloaded.
		Entity.RemovalReason reason = item.getRemovalReason();
		DropLoss loss = item.getItem().isEmpty() ? DropLoss.PICKED_UP
				: reason == null || !reason.shouldDestroy() ? DropLoss.UNLOADED
				: DropLoss.GONE;
		dropLosses.put(id, loss);
		tracker.lose(id, host, level.getServer().getTickCount());
	}

	/** Places again the drops that met a live placed host this tick; still meeting one, a drop gets a fresh id. */
	void retry() {
		if (pendingDrops.isEmpty()) {
			return;
		}
		List<ItemEntity> pending = List.copyOf(pendingDrops);
		pendingDrops.clear();
		for (ItemEntity item : pending) {
			if (item.level() instanceof ServerLevel level) {
				placeDropped(level, item, true);
			}
		}
	}

	/** How the drop of {@code id} was lost, forgotten once read; null when it was not a lost drop. */
	@Nullable DropLoss takeLoss(UUID id) {
		return dropLosses.remove(id);
	}

	/** Forgets how the drop of {@code id} was lost. */
	void forget(UUID id) {
		dropLosses.remove(id);
	}
}
