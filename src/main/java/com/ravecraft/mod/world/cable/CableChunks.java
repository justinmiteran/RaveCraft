package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.cable.device.DevicePos;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.level.ChunkPos;
import org.jspecify.annotations.Nullable;

/**
 * The devices of one {@link CableNetwork} by chunk, made again on the first lookup after a change: checked when their
 * chunk loads, and saved with it when it unloads.
 */
public final class CableChunks {
	private final CableNetwork network;
	/** The devices of each chunk, or null since the last change. */
	private @Nullable Map<ChunkPos, List<DevicePos>> byChunk;

	CableChunks(CableNetwork network) {
		this.network = network;
	}

	/**
	 * Checks the devices of a chunk that just loaded: those whose block is gone leave the graph.
	 *
	 * @param chunk the chunk
	 */
	public void chunkLoaded(ChunkPos chunk) {
		devicesIn(chunk).forEach(network.changes()::mark);
	}

	/**
	 * Saves the cables, when they changed, as a chunk holding devices unloads: its blocks are saved now, and the
	 * cables must not lag behind them if the server is then stopped without saving.
	 *
	 * @param chunk the chunk
	 */
	public void chunkUnloaded(ChunkPos chunk) {
		if (network.isDirty() && !devicesIn(chunk).isEmpty()) {
			network.level().getDataStorage().scheduleSave();
		}
	}

	/** The devices of {@code chunk}. */
	List<DevicePos> devicesIn(ChunkPos chunk) {
		if (byChunk == null) {
			Map<ChunkPos, List<DevicePos>> index = new HashMap<>();
			for (DevicePos pos : network.graph().devices().keySet()) {
				index.computeIfAbsent(ChunkPos.containing(CableDevice.blockPos(pos)), c -> new ArrayList<>()).add(pos);
			}
			byChunk = index;
		}
		return byChunk.getOrDefault(chunk, List.of());
	}

	/** The graph changed: the index is made again on the next lookup. */
	void invalidate() {
		byChunk = null;
	}
}
