package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.acoustics.debug.view.PathView;
import com.ravecraft.mod.core.acoustics.debug.view.RoomView;
import com.ravecraft.mod.core.audio.stream.OutputKey;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * The latest sound view snapshots, published by the schedulers while a layer is on and read by the renderer. Each
 * snapshot is immutable; they are swapped whole. Client thread only (ticks and level rendering both run on it).
 */
public final class SoundViewSnapshots {
	private final Map<OutputKey, PathView> paths = new LinkedHashMap<>();
	private final Collection<PathView> pathsView = Collections.unmodifiableCollection(paths.values());
	private @Nullable RoomView listenerRoom;
	private final @Nullable RoomView[] slotRooms = new RoomView[2];

	/**
	 * The last path traced for each audible speaker, loudest first.
	 *
	 * @return the paths, loudest first
	 */
	public Collection<PathView> paths() {
		return pathsView;
	}

	/**
	 * The last room measured around the listener, or null.
	 *
	 * @return the listener's room, or null
	 */
	public @Nullable RoomView listenerRoom() {
		return listenerRoom;
	}

	/**
	 * The last room measured around the speaker of reverb slot {@code slot} (0 or 1), or null.
	 *
	 * @param slot the reverb slot, 0 or 1
	 * @return the room of that slot's speaker, or null
	 */
	public @Nullable RoomView slotRoom(int slot) {
		return slotRooms[slot];
	}

	void putPath(PathView view) {
		paths.put(view.key(), view);
	}

	/** Forgets the paths of the speakers no longer audible, and orders the rest as {@code audibleIds} (loudest first). */
	void retainPaths(List<OutputKey> audibleIds) {
		if (paths.isEmpty()) {
			return;
		}
		Map<OutputKey, PathView> kept = new LinkedHashMap<>();
		for (OutputKey id : audibleIds) {
			PathView view = paths.get(id);
			if (view != null) {
				kept.put(id, view);
			}
		}
		paths.clear();
		paths.putAll(kept);
	}

	void clearPaths() {
		paths.clear();
	}

	void listenerRoom(@Nullable RoomView view) {
		listenerRoom = view;
	}

	void slotRoom(int slot, @Nullable RoomView view) {
		slotRooms[slot] = view;
	}

	void clearRooms() {
		listenerRoom = null;
		slotRooms[0] = null;
		slotRooms[1] = null;
	}
}
